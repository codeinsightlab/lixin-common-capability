import com.lixin.capability.digiwin.e10.annotation.Schema.*;

// Local SDK loopback case only.
@Document(group="OAPI_IM", object="OAPI_IM_TRANSACTION_DOC", code="IssueEdit", title="测试交易单更新",
    module="wm", path="mes/wm/sample-edit", permission="mes:wm:sample-edit",
    identity="doc_no", site="om_site_id", order="doc_no desc", kind="1100",
    ops={
        @Op(value="query", permission="query", label="查询"),
        @Op(value="read", permission="read", label="详情"),
        @Op(value="update", permission="update", label="更新")
    },
    fields={
        @Field(area="search", path="doc_no", label="单号", type="input", operator="eq"),
        @Field(area="list", path="doc_no", label="单号", type="documentNo"),
        @Field(area="header", path="doc_no", label="单号", type="text"),
        @Field(area="line", path="stock_in_detail.seq", label="序号", type="number"),
        @Field(area="line", path="stock_in_detail.business_qty", label="数量", type="number"),
        @Field(area="editHeader", path="doc_no", label="单号", type="input", readonly=true),
        @Field(area="editLine", path="stock_in_detail.seq", label="序号", type="number", readonly=true),
        @Field(area="editLine", path="stock_in_detail.business_qty", label="数量", type="number", required=true)
    })
public final class IssueEdit {}
