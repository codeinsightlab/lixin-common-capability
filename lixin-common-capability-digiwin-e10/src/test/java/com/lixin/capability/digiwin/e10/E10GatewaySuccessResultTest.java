package com.lixin.capability.digiwin.e10;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.lixin.capability.digiwin.e10.request.im.TransactionDocConfirmRequest;
import com.lixin.capability.digiwin.e10.request.im.TransactionDocReadRequest;
import com.lixin.capability.digiwin.e10.request.im.TransferDocReadRequest;
import com.lixin.capability.digiwin.e10.response.im.TransactionDocReadResponseDataTransactionDocD;
import com.lixin.capability.digiwin.e10.response.im.TransferDocReadResponseDataTransferDocD;
import com.lixin.capability.digiwin.e10.response.im.TransactionDocConfirmResponseData;
import com.lixin.capability.digiwin.e10.response.E10OperationBusinessResponse;
import com.lixin.capability.digiwin.e10.gateway.OapiImGateway;
import com.lixin.capability.digiwin.e10.gateway.OapiPoGateway;
import com.lixin.capability.digiwin.e10.response.po.PurchaseReturnQueryRow;
import com.lixin.capability.digiwin.e10.response.po.PurchaseReturnReadResponseDataPurchaseReturnD;
import com.lixin.capability.digiwin.e10.request.po.PurchaseArrivalReadRequest;
import com.lixin.capability.digiwin.e10.request.po.PurchaseReturnReadRequest;
import com.lixin.capability.digiwin.e10.response.po.PurchaseReturnReadResponseData;
import com.lixin.capability.digiwin.e10.response.po.PurchaseArrivalReadResponseDataPurchaseArrivalD;
import com.lixin.capability.digiwin.e10.gateway.OapiMoGateway;
import com.lixin.capability.digiwin.e10.request.E10QueryRequest;
import com.lixin.capability.digiwin.e10.response.E10BusinessResponse;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import static org.junit.jupiter.api.Assertions.*;

/** Only synthetic loopback responses. HTTP, business and protocol failure are independent. */
class E10GatewaySuccessResultTest {
    @Test void executionFailureThrowsWithHttpCodeOriginalExecutionAndParameter() throws Exception {
        String raw = envelope("-1", "{\"fixture_unknown\":null}");
        local(200, bytes(raw), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class, () -> query(client));
            assertEquals(E10Exception.Reason.EXECUTION, error.getReason());
            assertEquals("e10.oapi.wo.list.data.query.get", error.getServiceName());
            assertEquals(Integer.valueOf(200), error.getHttpStatus());
            assertEquals(raw, error.getRawResponse());
            assertEquals("-1", error.getResponse().getExecution().getCode());
            assertTrue(error.getResponse().getParameter().path("fixture_unknown").isNull());
            assertEquals(E10Response.ExecutionStatus.FAILURE, error.getResponse().getExecutionStatus());
            assertEquals(error.getCorrelationId(), error.getResponse().getCorrelationId());
        });
    }

    @Test void partialResultsThrowAndRemainIndependentOfOverallFailure() throws Exception {
        String parameter = "{\"result\":{\"success\":[{\"fixture_key\":1}],\"error\":[{\"fixture_key\":2}]}}";
        for (String code : new String[]{"0", "-1", "new-code"}) local(200, bytes(envelope(code, parameter)), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class, () -> query(client));
            E10Response source = error.getResponse();
            assertFalse(source.isSuccess()); assertEquals(E10Response.ItemStatus.PARTIAL_SUCCESS, source.getItemStatus());
            assertEquals("0".equals(code) ? E10Response.ExecutionStatus.SUCCESS
                    : "-1".equals(code) ? E10Response.ExecutionStatus.FAILURE : E10Response.ExecutionStatus.UNKNOWN,
                    source.getExecutionStatus());
            assertEquals(1, source.getParameter().path("result").path("success").size());
            assertEquals(1, source.getParameter().path("result").path("error").size());
            assertEquals("0".equals(code) ? E10Exception.Reason.RESULT_ERROR : E10Exception.Reason.EXECUTION, error.getReason());
        });
    }

    @Test void executionZeroWithOnlyErrorsIsStillBusinessException() throws Exception {
        local(200, bytes(envelope("0", "{\"result\":{\"error\":[{\"fixture_error\":true}]}}")), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class, () -> query(client));
            assertEquals(E10Exception.Reason.RESULT_ERROR, error.getReason());
            assertEquals(E10Response.ItemStatus.ALL_FAILED, error.getResponse().getItemStatus());
        });
    }

    @Test void typedItemFailureThrowsWithoutInventingSuccessfulRows() throws Exception {
        local(200, bytes(envelope("-1", "{\"fixture_error\":true}")), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiImGateway(client).item().query(E10QueryRequest.builder().build()));
            assertEquals(E10Exception.Reason.EXECUTION, error.getReason());
            assertTrue(error.getResponse().getParameter().path("fixture_error").booleanValue());
            assertFalse(error.getResponse().getParameter().has("rows"));
        });
    }

    @Test void typedItemSuccessDirectlyReturnsBusinessDataWithoutHttpBranches() throws Exception {
        local(200, bytes(envelope("0", "{\"rows\":[{\"item_no\":\"fixture\"}]}")), 4096, client -> {
            com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse<com.lixin.capability.digiwin.e10.response.E10Item> result =
                    new OapiImGateway(client).item().query(E10QueryRequest.builder().build());
            assertEquals("fixture", result.getRows().get(0).getItemNo());
            assertEquals("0", result.getExecution().getCode()); assertEquals(200, result.getHttpStatus());
        });
    }

    @Test void httpFailuresThrowAtGatewayBoundaryAndPreserveDiagnosticPriority() throws Exception {
        int[] statuses = {500, 503, 401, 429};
        byte[][] bodies = {bytes(envelope("0", "{\"rows\":[]}")), new byte[]{(byte) 0xff}, new byte[0], new byte[1024]};
        for (int i = 0; i < statuses.length; i++) {
            final int status = statuses[i];
            local(status, bodies[i], 512, client -> {
                E10Exception error = assertThrows(E10Exception.class, () -> query(client));
                assertEquals(E10Exception.Reason.HTTP_STATUS, error.getReason());
                assertEquals(Integer.valueOf(status), error.getHttpStatus());
                assertNull(error.getResponse());
                if (status == 503 || status == 429) { assertNull(error.getRawResponse()); assertNotNull(error.getCause()); }
                if (status == 429) assertEquals(E10Exception.Outcome.UNKNOWN, error.getOutcome());
            });
        }
    }

    @Test void typedItemHttpFailureThrowsBeforeBusinessParsing() throws Exception {
        local(503, bytes("not-json"), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiImGateway(client).item().query(E10QueryRequest.builder().build()));
            assertEquals(E10Exception.Reason.HTTP_STATUS, error.getReason());
            assertEquals(Integer.valueOf(503), error.getHttpStatus());
        });
    }

    @Test void malformed2xxStillThrowsInsteadOfReturningUntrustedBusinessResult() throws Exception {
        byte[][] malformed = {new byte[]{(byte) 0xff}, bytes("not-json"), bytes(envelope("0", "{\"result\":[]}"))};
        for (int i = 0; i < malformed.length; i++) {
            final E10Exception.Reason reason = i == 2 ? E10Exception.Reason.PROTOCOL : E10Exception.Reason.JSON_PARSE;
            local(200, malformed[i], 4096, client -> {
                E10Exception error = assertThrows(E10Exception.class, () -> query(client));
                assertEquals(reason, error.getReason()); assertEquals(Integer.valueOf(200), error.getHttpStatus());
            });
        }
    }

    @Test void genericClientRetainsStrictBusinessExceptionCompatibility() throws Exception {
        local(200, bytes(envelope("-1", "{}")), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> client.execute("e10.oapi.wo.list.data.query.get", new ObjectMapper().createObjectNode()));
            assertEquals(E10Exception.Reason.EXECUTION, error.getReason()); assertNotNull(error.getResponse());
        });
    }

    @Test void otherGroupGatewaysAlsoPropagateBusinessAndHttpFailures() throws Exception {
        local(200, bytes(envelope("-1", "{}")), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiImGateway(client).item().create(new com.lixin.capability.digiwin.e10.request.im.ItemCreateRequest()));
            assertEquals(E10Exception.Reason.EXECUTION, error.getReason());
        });
        local(403, bytes("fixture"), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiImGateway(client).item().read(new com.lixin.capability.digiwin.e10.request.im.ItemReadRequest()));
            assertEquals(E10Exception.Reason.HTTP_STATUS, error.getReason());
            assertEquals(Integer.valueOf(403), error.getHttpStatus());
        });
    }

    @Test void moQueryDirectRowsKeepsOptionalCountMissingNullAndExactValue() throws Exception {
        for (String parameter : new String[]{"{\"rows\":[]}", "{\"rows\":[],\"cnt\":null}", "{\"rows\":[],\"cnt\":12}"})
            local(200, bytes(envelope("0", parameter)), 4096, client -> {
                com.lixin.capability.digiwin.e10.response.E10QueryBusinessResponse<com.lixin.capability.digiwin.e10.response.mo.MoQueryRow> result =
                        new OapiMoGateway(client).mo().query(E10QueryRequest.builder().build());
                assertTrue(result.getRows().isEmpty());
                try { assertEquals(new ObjectMapper().readTree(parameter).path("cnt"), result.getCnt()); }
                catch (java.io.IOException e) { throw new AssertionError(e); }
            });
    }

    @Test void exchangeKeepsUnknownFieldsWithoutKeepingSuccessArrayInMetadata() throws Exception {
        String parameter = "{\"extra\":null,\"result\":{\"success\":[{\"doc_no\":\"fixture\",\"future\":[1]}],"
                + "\"error\":[],\"extension\":{\"flag\":true}}}";
        local(200, bytes(envelope("0", parameter)), 4096, client -> {
            E10OperationBusinessResponse<TransactionDocConfirmResponseData> result =
                    new OapiImGateway(client).transactionDoc().confirm(new TransactionDocConfirmRequest());
            ObjectNode metadata = (ObjectNode) result.getMetadata();
            assertTrue(metadata.path("extra").isNull());
            assertFalse(metadata.path("result").has("success"));
            assertTrue(metadata.at("/result/error").isArray());
            ((ObjectNode) metadata.at("/result/extension")).removeAll();
            assertTrue(result.getMetadata().at("/result/extension/flag").booleanValue());
            TransactionDocConfirmResponseData row = result.getRecords().get(0);
            assertEquals("fixture", row.getDocNo());
            ((ObjectNode) row.getSource()).removeAll();
            assertEquals(1, row.getSource().at("/future/0").intValue());
        });
    }

    @Test void mappingFailureRetainsServiceAndOriginalBody() throws Exception {
        String raw = envelope("0", "{\"rows\":[{\"doc_no\":false}]}");
        local(200, bytes(raw), 4096, client -> {
            E10Exception e = assertThrows(E10Exception.class, () -> query(client));
            assertEquals(E10Exception.Reason.PROTOCOL, e.getReason());
            assertEquals("e10.oapi.wo.list.data.query.get", e.getServiceName());
            assertEquals(raw, e.getRawResponse());
            assertEquals(e.getCorrelationId(), e.getResponse().getCorrelationId());
        });
    }

    @Test void externalCallerOnlyNeedsGatewayQueryGetRows() throws Exception {
        local(200, bytes(envelope("0", "{\"rows\":[{\"doc_no\":\"fixture\",\"plan_qty\":1.25}]}")), 4096, client -> {
            OapiMoGateway gateway = new OapiMoGateway(client);
            E10QueryRequest request = E10QueryRequest.builder().pageNo(1).pageSize(20).build();
            java.util.List<com.lixin.capability.digiwin.e10.response.mo.MoQueryRow> rows =
                    gateway.mo().query(request).getRows();
            assertEquals("fixture", rows.get(0).getDocNo());
            assertEquals(new java.math.BigDecimal("1.25"), rows.get(0).getPlanQty());
            assertThrows(UnsupportedOperationException.class, rows::clear);
        });
    }

    @Test void purchaseReturnQueryPreservesNumericAndTextPieces() throws Exception {
        String rows = "{\"rows\":[{\"pieces\":0},{\"pieces\":12.5},{\"pieces\":\"001\"},{\"pieces\":null},{}]}";
        local(200, bytes(envelope("0", rows)), 4096, client -> {
            java.util.List<PurchaseReturnQueryRow> result = new OapiPoGateway(client)
                    .purchaseReturn().query(E10QueryRequest.builder().build()).getRows();
            assertEquals("0", result.get(0).getPieces());
            assertTrue(result.get(0).getSource().get("pieces").isNumber());
            assertEquals("12.5", result.get(1).getPieces());
            assertEquals("001", result.get(2).getPieces());
            assertNull(result.get(3).getPieces());
            assertNull(result.get(4).getPieces());
        });
        for (String bad : new String[]{"false", "{}", "[]"}) {
            local(200, bytes(envelope("0", "{\"rows\":[{\"pieces\":" + bad + "}]}")), 4096, client -> {
                E10Exception error = assertThrows(E10Exception.class, () -> new OapiPoGateway(client)
                        .purchaseReturn().query(E10QueryRequest.builder().build()));
                assertEquals(E10Exception.Reason.PROTOCOL, error.getReason());
            });
        }
    }

    @Test void aggregatesFieldTypesAcrossHeadersAndNestedLines() throws Exception {
        String data = "{\"doc_no\":42,\"purchase_return_detail\":[{\"business_qty\":\"PRIVATE-VALUE\","
                + "\"item_no\":false},null,{\"item_no\":false}]},{\"purchase_return_detail\":{}}";
        local(200, bytes(readEnvelope(data)), 4096, client -> {
            PurchaseReturnReadRequest key = new PurchaseReturnReadRequest();
            key.setDocNo("fixture");
            E10Exception error = assertThrows(E10Exception.class,
                    () -> new OapiPoGateway(client).purchaseReturn().read(key));
            String text = error.getErrorMessage();
            assertEquals(E10Exception.Reason.PROTOCOL, error.getReason());
            assertFalse(error.isDefinitiveFailure());
            assertTrue(text.contains("result.success[0].doc_no"));
            assertTrue(text.contains("purchase_return_detail[0].business_qty"));
            assertTrue(text.contains("purchase_return_detail[0].item_no"));
            assertTrue(text.contains("purchase_return_detail[1] 类型不匹配"));
            assertTrue(text.contains("result.success[1].purchase_return_detail"));
            assertFalse(text.contains("PRIVATE-VALUE"));
            assertFalse(text.contains("[2].item_no"));
            assertNotNull(error.getResponse());
            assertThrows(IllegalArgumentException.class, () -> PurchaseReturnReadResponseData.from(
                    new ObjectMapper().readTree("{\"doc_no\":42}")));
        });
    }

    @Test void aggregatesQueryRowsWithoutReportingValues() throws Exception {
        String rows = "{\"rows\":[{\"pieces\":false},{\"doc_no\":99}]}";
        local(200, bytes(envelope("0", rows)), 4096, client -> {
            E10Exception error = assertThrows(E10Exception.class, () -> new OapiPoGateway(client)
                    .purchaseReturn().query(E10QueryRequest.builder().build()));
            assertTrue(error.getErrorMessage().contains("rows[0].pieces"));
            assertTrue(error.getErrorMessage().contains("rows[1].doc_no"));
        });
    }

    @Test void returnReadAcceptsNumericAndTextPieceCountsOnly() throws Exception {
        PurchaseReturnReadRequest key = new PurchaseReturnReadRequest();
        key.setDocNo("fixture");
        for (String value : new String[]{"0", "2.5", "\"001\"", "null", "true", "{}", "[]"}) {
            String data = "{\"number_of_pieces\":" + value + "}";
            local(200, bytes(readEnvelope(data)), 4096, client -> {
                OapiPoGateway gateway = new OapiPoGateway(client);
                if ("true".equals(value) || "{}".equals(value) || "[]".equals(value)) {
                    E10Exception error = assertThrows(E10Exception.class, () -> gateway.purchaseReturn().read(key));
                    assertEquals(E10Exception.Reason.PROTOCOL, error.getReason());
                    return;
                }
                PurchaseReturnReadResponseData row = gateway.purchaseReturn().read(key).getRecords().get(0);
                assertEquals("null".equals(value) ? null : value.replace("\"", ""), row.getNumberOfPieces());
                assertEquals("0".equals(value) || "2.5".equals(value), row.getSource().get("number_of_pieces").isNumber());
            });
        }
    }

    @Test void returnReadAcceptsNumericOrTextUntaxedAmountAfterPieces() throws Exception {
        PurchaseReturnReadRequest key = new PurchaseReturnReadRequest();
        key.setDocNo("fixture");
        String prefix = "{\"number_of_pieces\":3,\"trans_curr_not_tax_amount\":";
        for (String value : new String[]{"0", "-12.75", "\"001.20\"", "null"}) {
            local(200, bytes(readEnvelope(prefix + value + "}")), 4096, client -> {
                PurchaseReturnReadResponseData row = new OapiPoGateway(client).purchaseReturn()
                        .read(key).getRecords().get(0);
                assertEquals("3", row.getNumberOfPieces());
                assertEquals("null".equals(value) ? null : value.replace("\"", ""), row.getTransCurrNotTaxAmount());
                assertEquals("0".equals(value) || "-12.75".equals(value),
                        row.getSource().get("trans_curr_not_tax_amount").isNumber());
            });
        }
        for (String invalid : new String[]{"true", "{}", "[]"}) {
            local(200, bytes(readEnvelope(prefix + invalid + "}")), 4096, client -> {
                E10Exception error = assertThrows(E10Exception.class,
                        () -> new OapiPoGateway(client).purchaseReturn().read(key));
                assertTrue(error.getErrorMessage().contains("trans_curr_not_tax_amount"));
                assertTrue(error.getErrorMessage().contains("NUMBER 或 STRING"));
                assertEquals(E10Exception.Reason.PROTOCOL, error.getReason());
            });
        }
    }

    @Test void returnReadMapsNumericHeaderAndMixedDetailWithoutChangingSource() throws Exception {
        PurchaseReturnReadRequest key = new PurchaseReturnReadRequest();
        key.setDocNo("fixture");
        String data = "{\"local_curr_not_tax_amount\":-42.5,\"trans_curr_tax\":0,\"local_curr_tax\":3.5,"
                + "\"doc_order\":2,\"purchase_return_detail\":[{\"number_of_pieces\":3,\"minus_stock_in_qty\":false,"
                + "\"stock_out_business_qty\":1.5,\"settlement_local_curr_not_tax_amount\":10,\"settlement_local_curr_tax\":1,"
                + "\"settlement_trans_curr_not_tax_amount\":20,\"settlement_trans_curr_tax\":2},"
                + "{\"minus_stock_in_qty\":\"Y\",\"number_of_pieces\":\"003\",\"stock_out_business_qty\":null}]}";
        local(200, bytes(readEnvelope(data)), 4096, client -> {
            PurchaseReturnReadResponseData row = new OapiPoGateway(client).purchaseReturn().read(key).getRecords().get(0);
            assertEquals("-42.5", row.getLocalCurrNotTaxAmount());
            assertEquals("0", row.getTransCurrTax());
            assertEquals("3.5", row.getLocalCurrTax());
            assertEquals("2", row.getDocOrder());
            PurchaseReturnReadResponseDataPurchaseReturnD line = row.getPurchaseReturnDetail().get(0);
            assertEquals("3", line.getNumberOfPieces());
            assertEquals("false", line.getMinusStockInQty());
            assertEquals("1.5", line.getStockOutBusinessQty());
            assertEquals("10", line.getSettlementLocalCurrNotTaxAmount());
            assertEquals("1", line.getSettlementLocalCurrTax());
            assertEquals("20", line.getSettlementTransCurrNotTaxAmount());
            assertEquals("2", line.getSettlementTransCurrTax());
            assertTrue(line.getSource().get("minus_stock_in_qty").isBoolean());
            assertTrue(row.getSource().get("local_curr_not_tax_amount").isNumber());
            PurchaseReturnReadResponseDataPurchaseReturnD second = row.getPurchaseReturnDetail().get(1);
            assertEquals("Y", second.getMinusStockInQty());
            assertEquals("003", second.getNumberOfPieces());
            assertNull(second.getStockOutBusinessQty());
        });
    }

    @Test void returnReadRejectsWrongScalarKinds() {
        ObjectMapper mapper = new ObjectMapper();
        assertThrows(IllegalArgumentException.class, () -> PurchaseReturnReadResponseData.from(
                mapper.readTree("{\"local_curr_not_tax_amount\":true}")));
        assertThrows(IllegalArgumentException.class, () -> PurchaseReturnReadResponseDataPurchaseReturnD.from(
                mapper.readTree("{\"minus_stock_in_qty\":1}")));
    }

    @Test void arrivalBatchReadAllowsNumericDeviationQuantityWithoutChangingText() throws Exception {
        String field = "accept_deviation_inventory_unit_qty";
        String data = "{\"arrival_data_detail\":[{\"" + field + "\":2.5},{\"" + field + "\":0},"
                + "{\"" + field + "\":\"02.50\"},{\"" + field + "\":null},{}]}";
        local(200, bytes(readEnvelope(data)), 4096, client -> {
            PurchaseArrivalReadRequest key = new PurchaseArrivalReadRequest();
            key.setDocNo("fixture");
            java.util.List<PurchaseArrivalReadResponseDataPurchaseArrivalD> lines = new OapiPoGateway(client)
                    .purchaseArrival().read(java.util.Collections.singletonList(key)).getRecords().get(0).getArrivalDataDetail();
            assertEquals("2.5", lines.get(0).getAcceptDeviationInventoryUnitQty());
            assertTrue(lines.get(0).getSource().get(field).isNumber());
            assertEquals("0", lines.get(1).getAcceptDeviationInventoryUnitQty());
            assertEquals("02.50", lines.get(2).getAcceptDeviationInventoryUnitQty());
            assertNull(lines.get(3).getAcceptDeviationInventoryUnitQty());
            assertNull(lines.get(4).getAcceptDeviationInventoryUnitQty());
        });
        for (String bad : new String[]{"true", "{}", "[]"}) {
            String invalid = "{\"arrival_data_detail\":[{\"" + field + "\":" + bad + "}]}";
            local(200, bytes(readEnvelope(invalid)), 4096, client -> {
                PurchaseArrivalReadRequest key = new PurchaseArrivalReadRequest();
                key.setDocNo("fixture");
                E10Exception error = assertThrows(E10Exception.class,
                        () -> new OapiPoGateway(client).purchaseArrival().read(key));
                assertTrue(error.getErrorMessage().contains("accept_deviation_inventory_unit_qty"));
                assertTrue(error.getErrorMessage().contains("NUMBER 或 STRING"));
                assertEquals(E10Exception.Reason.PROTOCOL, error.getReason());
            });
        }
    }

    @Test void transferReadPreservesNumericLineFieldsAndLegacyText() throws Exception {
        String data = "{\"transfer_doc_detail\":[{\"sn_collect_qty\":2.5,\"transfer_business_qty\":3,"
                + "\"udf001\":1,\"udf002\":2,\"udf003\":3,\"udf011\":11,\"udf012\":12,\"udf013\":13},"
                + "{\"sn_collect_qty\":\"02.50\",\"udf001\":null}]}";
        local(200, bytes(readEnvelope(data)), 4096, client -> {
            TransferDocReadRequest request = new TransferDocReadRequest();
            request.setDocNo("fixture");
            java.util.List<TransferDocReadResponseDataTransferDocD> lines = new OapiImGateway(client)
                    .transferDoc().read(request).getRecords().get(0).getTransferDocDetail();
            TransferDocReadResponseDataTransferDocD first = lines.get(0);
            assertEquals("2.5", first.getSnCollectQty());
            assertEquals("3", first.getTransferBusinessQty());
            assertTrue(first.getSource().get("sn_collect_qty").isNumber());
            assertEquals("13", first.getUdf013());
            assertEquals("02.50", lines.get(1).getSnCollectQty());
            assertNull(lines.get(1).getUdf001());
            assertNull(lines.get(1).getUdf002());
        });
    }

    @Test void transactionReadPreservesBooleanAndNumericLineFields() throws Exception {
        String data = "{\"stock_in_detail\":[{\"sn_collect_qty\":0,\"post_gl_indicator\":false,\"transfer_asset_status\":1}]}";
        local(200, bytes(readEnvelope(data)), 4096, client -> {
            TransactionDocReadRequest request = new TransactionDocReadRequest();
            request.setDocNo("fixture");
            TransactionDocReadResponseDataTransactionDocD line = new OapiImGateway(client)
                    .transactionDoc().read(request).getRecords().get(0).getStockInDetail().get(0);
            assertEquals("0", line.getSnCollectQty());
            assertEquals("false", line.getPostGlIndicator());
            assertTrue(line.getSource().get("post_gl_indicator").isBoolean());
            assertEquals("1", line.getTransferAssetStatus());
        });
    }

    @Test void readRejectsUnobservedLineTypes() throws Exception {
        for (String field : new String[]{"\"sn_collect_qty\":true", "\"post_gl_indicator\":1",
                "\"transfer_asset_status\":{}", "\"sn_collect_qty\":[]"}) {
            String data = "{\"stock_in_detail\":[{" + field + "}]}";
            local(200, bytes(readEnvelope(data)), 4096, client -> {
                TransactionDocReadRequest request = new TransactionDocReadRequest();
                request.setDocNo("fixture");
                E10Exception error = assertThrows(E10Exception.class,
                        () -> new OapiImGateway(client).transactionDoc().read(request));
                assertEquals(E10Exception.Reason.PROTOCOL, error.getReason());
            });
        }
    }

    private static String readEnvelope(String data) {
        return envelope("0", "{\"result\":{\"success\":[" + data + "],\"error\":[]}}");
    }

    @Test void secondPageRequestsCountAndPreservesMissingOrProvidedTotal() throws Exception {
        E10QueryRequest request = E10QueryRequest.builder().pageNo(2).pageSize(5).getCount(true).build();
        assertEquals(2, request.toParameterNode().path("page_no").intValue());
        assertTrue(request.toParameterNode().path("is_get_count").booleanValue());
        for (String suffix : new String[]{"", ",\"cnt\":23", ",\"cnt\":0", ",\"cnt\":null"}) {
            String parameter = "{\"rows\":[{}]" + suffix + "}";
            com.fasterxml.jackson.databind.JsonNode expected = new ObjectMapper().readTree(parameter).path("cnt");
            local(200, bytes(envelope("0", parameter)), 4096, client ->
                    assertEquals(expected, new OapiMoGateway(client).mo().query(request).getCnt()));
        }
    }

    private static E10BusinessResponse query(E10OapiClient client) {
        return new OapiMoGateway(client).mo().query(E10QueryRequest.builder().build());
    }
    private static byte[] bytes(String value) { return value.getBytes(StandardCharsets.UTF_8); }
    private static String envelope(String code, String parameter) {
        return "{\"std_data\":{\"execution\":{\"code\":\"" + code + "\"},\"parameter\":" + parameter + "}}";
    }

    /** One bounded request per fixture; defaults cannot be redirected to an external endpoint. */
    private static void local(int status, byte[] body, int limit, Consumer<E10OapiClient> action) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        AtomicInteger calls = new AtomicInteger();
        server.createContext("/fixture", exchange -> {
            try {
                calls.incrementAndGet();
                byte[] buffer = new byte[1024];
                while (exchange.getRequestBody().read(buffer) != -1) { }
                exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
                if (body.length != 0) exchange.getResponseBody().write(body);
            } finally { exchange.close(); }
        });
        server.start();
        try (E10OapiClient client = E10OapiClient.builder()
                .endpoint("http://127.0.0.1:" + server.getAddress().getPort() + "/fixture")
                .host(new E10Host("5.7", "fixture", "+8", "127.0.0.1", "", "zh_CN", "fixture"))
                .service(new E10Service("fixture", "fixture", "fixture"))
                .maxResponseBytes(limit).requestTimeoutMillis(3000).build()) {
            action.accept(client);
            assertEquals(1, calls.get());
        } finally { server.stop(0); }
    }
}
