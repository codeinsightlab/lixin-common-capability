import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ktg.common.core.domain.model.LoginUser;
import com.ktg.common.exception.ServiceException;
import com.ktg.common.factory.FactoryContext;
import com.ktg.mes.wm.generated.issue.*;
import com.ktg.mes.wm.generated.issueedit.*;
import com.lixin.capability.digiwin.e10.*;
import com.lixin.capability.digiwin.e10.request.im.TransactionDocConfirmRequest;
import com.lixin.capability.digiwin.e10.request.im.TransactionDocCreateRequest;
import com.lixin.capability.digiwin.e10.request.im.TransactionDocUpdateRequest;
import com.lixin.capability.digiwin.e10.request.im.TransactionDocVoidRequest;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** Local-only SDK exercises. Does not load a project application or any ERP endpoint. */
public final class Loop {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicInteger HITS = new AtomicInteger();
    private static volatile JsonNode last;
    private static volatile String service;
    private static volatile String queryIdentity = "W1";
    private static volatile boolean wrongReadIdentity;
    private static volatile boolean wrongQuery, wrongRead, wrongKind, wrongResult;

    private static void blocked(Runnable action, int calls) {
        int before = HITS.get();
        try {
            action.run();
            throw new AssertionError("Expected guard");
        } catch (ServiceException expected) {
            assert HITS.get() == before + calls;
        }
    }

    private static void verify(E10GatewayRegistry registry) throws Exception {
        for (String action : new String[]{"query","read","create","update","confirm","disConfirm","delete","void","print"}) {
            Class<?> input = action.equals("query") ? IssueDTO.Query.class : action.equals("create") ? IssueDTO.Create.class
                    : action.equals("update") ? IssueDTO.Update.class : IssueDTO.Action.class;
            java.lang.reflect.Method method = IssueController.class.getMethod(action.equals("void") ? "voidOperation" : action, input);
            assert ("/" + action).equals(method.getAnnotation(PostMapping.class).value()[0]);
            assert ("@ss.hasPermi('mes:wm:sample-issue:" + action + "')").equals(method.getAnnotation(PreAuthorize.class).value());
        }
        IssueService issue = new IssueService(registry, new IssueBusiness());
        IssueDTO.Query search = new IssueDTO.Query();
        search.docNo = "W";
        search.docDate = new String[]{"2026-01-01", "2026-01-02"};
        search.approveStatus = "Y";
        blocked(() -> issue.query(search), 0);
        FactoryContext.bind(new FactoryContext.Snapshot(11, "PLANT"));
        LoginUser user = new LoginUser();
        user.setUserId(22L);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user, null));
        IssueVO.Page page = issue.query(search);
        assert "11:22".equals(page.scope) && page.total == 42 && page.rows.size() == 1;
        JsonNode terms = last.path("conditions");
        assert terms.size() == 6 && "om_site_id".equals(terms.get(0).path("field_name").asText());
        assert "PLANT".equals(terms.get(0).path("value").asText());
        assert "1100".equals(terms.get(1).path("value").asText());
        assert "%W%".equals(terms.get(2).path("value").asText());
        assert "2026-01-03".equals(terms.get(4).path("value").asText());
        assert "Y".equals(terms.get(5).path("value").asText());
        assert "doc_no".equals(last.path("orders").get(0).path("field_name").asText());
        assert "desc".equals(last.path("orders").get(0).path("order_type").asText());
        search.pageNum = 2;
        assert issue.query(search).total == null;

        IssueDTO.Action key = new IssueDTO.Action();
        key.docNo = "W1";
        IssueController controller = new IssueController(issue);
        wrongQuery = true;
        blocked(() -> controller.print(key), 1);
        blocked(() -> issue.voidOperation(key), 1);
        blocked(() -> issue.read(key), 1);
        blocked(() -> issue.confirm(key), 1);
        wrongQuery = false;
        wrongRead = true;
        blocked(() -> issue.read(key), 2);
        blocked(() -> issue.delete(key), 2);
        blocked(() -> controller.print(key), 2);
        blocked(() -> issue.voidOperation(key), 2);
        wrongRead = false;
        wrongKind = true;
        blocked(() -> issue.disConfirm(key), 2);
        wrongKind = false;
        IssueVO.Detail detail = issue.read(key);
        assert "W1".equals(detail.header.docNo);
        assert "A".equals(detail.lines.get(0).itemNo);
        assert new BigDecimal("2.5").equals(detail.lines.get(0).businessQty);

        int beforePrint = HITS.get();
        IssueVO.Detail printed = (IssueVO.Detail) controller.print(key).get("data");
        assert HITS.get() == beforePrint + 2 && service.endsWith(".read.get");
        assert "W1".equals(printed.header.docNo) && "A".equals(printed.lines.get(0).itemNo);

        IssueDTO.Create draft = new IssueDTO.Create();
        draft.header = new IssueDTO.Header();
        draft.header.employeeNo = "E1";
        IssueDTO.Line line = new IssueDTO.Line();
        line.itemNo = "ITEM";
        draft.lines.add(line);
        blocked(() -> issue.create(draft), 0);
        draft.header.docDate = "2026-01-01";
        blocked(() -> issue.create(draft), 0);
        line.businessQty = new BigDecimal("3.25");
        assert "1100-TEST".equals(issue.create(draft).message);
        assert "PLANT".equals(last.findValue("om_site_id").asText());
        assert "1100".equals(last.findValue("doc_type_no").asText());
        assert "E1".equals(last.findValue("employee_no").asText());
        assert "ITEM".equals(last.findValue("item_no").asText());
        assert line.businessQty.equals(last.findValue("business_qty").decimalValue());
        IssueDTO.Update change = new IssueDTO.Update();
        change.header = new IssueDTO.UpdateHeader();
        change.header.docNo = "W1";
        IssueDTO.UpdateLine updated = new IssueDTO.UpdateLine();
        updated.businessQty = BigDecimal.TEN;
        change.lines.add(updated);
        blocked(() -> issue.update(change), 2);
        updated.seq = java.math.BigInteger.ONE;
        assert "W1".equals(issue.update(change).message);
        assert service.endsWith(".update") && last.findValue("seq").asInt() == 1;
        assert last.findValue("business_qty").asInt() == 10 && last.findValue("item_no") == null;
        IssueService changed = new IssueService(registry, new IssueBusiness() {
            @Override public void beforeVoid(TransactionDocVoidRequest req) {
                req.setDocNo("OTHER");
            }
            @Override public void beforeUpdate(TransactionDocUpdateRequest req) {
                req.setDocNo("OTHER");
            }
            @Override public void beforeConfirm(TransactionDocConfirmRequest req) {
                req.setDocNo("OTHER");
            }
            @Override public void beforeCreate(TransactionDocCreateRequest req) {
                req.setOmSiteId("OTHER");
            }
        });
        blocked(() -> changed.create(draft), 0);
        blocked(() -> changed.confirm(key), 2);
        blocked(() -> changed.voidOperation(key), 2);
        blocked(() -> changed.update(change), 2);
        wrongResult = true;
        blocked(() -> issue.confirm(key), 3);
        blocked(() -> issue.voidOperation(key), 3);
        wrongResult = false;
        assert "W1".equals(issue.confirm(key).message) && service.endsWith(".approve");
        assert "W1".equals(issue.disConfirm(key).message) && service.endsWith(".disapprove");
        assert "W1".equals(issue.voidOperation(key).message) && service.endsWith(".invalid");
        assert "W1".equals(issue.delete(key).message) && service.endsWith(".delete");
    }

    private static void verifyUpdate(E10GatewayRegistry registry) {
        IssueEditService editor = new IssueEditService(registry, new IssueEditBusiness());
        IssueEditDTO.Query search = new IssueEditDTO.Query();
        assert "W1".equals(editor.query(search).rows.get(0).docNo);
        search.docNo = " ";
        assert editor.query(search).rows.size() == 1 && last.path("conditions").size() == 2;
        search.docNo = "W1";
        assert editor.query(search).rows.size() == 1;
        assert "=".equals(last.at("/conditions/2/operator").asText());
        queryIdentity = "W9";
        blocked(() -> editor.query(search), 1);
        IssueEditDTO.Action key = new IssueEditDTO.Action();
        key.docNo = "W1";
        blocked(() -> editor.read(key), 1);
        search.docNo = null;
        for (String invalid : new String[]{null, "", " \t", "\u3000"}) {
            queryIdentity = invalid;
            blocked(() -> editor.query(search), 1);
        }
        queryIdentity = "W1";
        wrongQuery = true;
        blocked(() -> editor.query(search), 1);
        wrongQuery = false;
        wrongReadIdentity = true;
        blocked(() -> editor.read(key), 2);
        wrongReadIdentity = false;
        IssueEditDTO.Update change = new IssueEditDTO.Update();
        change.header = new IssueEditDTO.Header();
        blocked(() -> editor.update(change), 0);
        change.header.docNo = "W1";
        IssueEditDTO.Line line = new IssueEditDTO.Line();
        line.businessQty = BigDecimal.ONE;
        change.lines.add(line);
        blocked(() -> editor.update(change), 2);
        line.seq = java.math.BigInteger.ONE;
        wrongRead = true;
        blocked(() -> editor.update(change), 2);
        wrongRead = false;
        assert "W1".equals(editor.update(change).message);
        assert service.endsWith(".update");
        assert last.findValue("seq").asInt() == 1;
        assert last.findValue("business_qty").asInt() == 1;
    }

    public static void main(String[] args) throws Exception {
        if (!Loop.class.desiredAssertionStatus()) throw new AssertionError("Use java -ea");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/fixture", exchange -> {
            try {
                HITS.incrementAndGet();
                service = JSON.readTree(exchange.getRequestHeaders().getFirst("digi-service")).path("name").asText();
                last = JSON.readTree(exchange.getRequestBody()).path("std_data").path("parameter");
                ObjectNode envelope = JSON.createObjectNode();
                ObjectNode std = envelope.putObject("std_data");
                std.putObject("execution").put("code", "0");
                ObjectNode data = std.putObject("parameter");
                if (service.equals("e10.oapi.transaction.doc.list.data.query.get")) {
                    if (last.path("page_no").asInt() == 1) data.put("cnt", 42);
                    ObjectNode row = data.putArray("rows").addObject()
                            .put("om_site_id", wrongQuery ? "OTHER" : "PLANT").put("doc_type_no", "1100");
                    if (queryIdentity != null) row.put("doc_no", queryIdentity);
                } else if (service.equals("e10.oapi.transaction.doc.details.data.read.get")) {
                    ObjectNode record = data.putObject("result").putArray("success").addObject();
                    record.put("doc_no", wrongReadIdentity ? "W9" : last.findValue("doc_no").asText()).put("om_site_id", wrongRead ? "OTHER" : "PLANT")
                          .put("doc_type_no", wrongKind ? "9999" : "1100");
                    record.putArray("stock_in_detail").addObject().put("seq", 1).put("item_no", "A").put("business_qty", 2.5);
                } else if (service.equals("e10.oapi.transaction.doc.data.create")) {
                    data.putObject("result").putArray("success").addObject().put("doc_no", "1100-TEST");
                } else if (service.matches("e10[.]oapi[.]transaction[.]doc[.]data[.](approve|disapprove|delete|invalid|update)")) {
                    data.putObject("result").putArray("success").addObject()
                        .put("doc_no", wrongResult ? "OTHER" : last.findValue("doc_no").asText());
                } else {
                    exchange.sendResponseHeaders(403, -1);
                    return;
                }
                byte[] bytes = JSON.writeValueAsBytes(envelope);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } finally {
                exchange.close();
            }
        });
        server.start();
        try (E10GatewayRegistry registry = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "logical-fixture", "fixture")).buildRegistry()) {
            verify(registry);
            verifyUpdate(registry);
            System.out.println("PASS typed SDK query/read/create/update/confirm/disConfirm/delete/void/print and scope guards " + HITS.get());
        } finally {
            FactoryContext.clear();
            SecurityContextHolder.clearContext();
            server.stop(0);
        }
    }
}
