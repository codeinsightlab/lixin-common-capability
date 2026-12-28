import com.lixin.capability.digiwin.e10.annotation.Schema.*;

@Document(group="OAPI_IM", object="OAPI_IM_TRANSACTION_DOC", code="Transactions", title="交易查询",
    module="inventory", path="reports/transactions", permission="reports:transactions",
    identity="doc_no", site="om_site_id", order="doc_no desc",
    ops={
        @Op(value="query", permission="list", label="查询"),
        @Op(value="read", permission="view", label="详情")
    },
    fields={
        @Field(area="search", path="doc_no", label="单号", type="input", operator="like"),
        @Field(area="list", path="doc_no", label="单号", type="documentNo"),
        @Field(area="list", path="doc_date", label="日期", type="date"),
        @Field(area="header", path="doc_no", label="单号", type="text"),
        @Field(area="line", path="stock_in_detail.item_no", label="物料", type="text")
    })
public final class Transactions {}
