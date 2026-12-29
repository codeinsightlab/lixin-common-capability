import com.lixin.capability.digiwin.e10.annotation.Schema.*;

@Document(group="OAPI_IM", object="OAPI_IM_TRANSACTION_DOC", code="Issue", title="普通出库",
    module="wm", path="mes/wm/sample-issue", permission="mes:wm:sample-issue",
    identity="doc_no", site="om_site_id", order="doc_no desc", kind="1100",
    ops={
        @Op(value="query", permission="query", label="查询"),
        @Op(value="read", permission="read", label="详情"),
        @Op(value="create", permission="create", label="新增")
    },
    fields={
        @Field(area="search", path="doc_no", label="单号", type="input", operator="like"),
        @Field(area="search", path="doc_date", label="日期", type="dateRange", operator="range"),
        @Field(area="search", path="approve_status", label="审核状态", type="input", operator="eq"),
        @Field(area="list", path="doc_no", label="单号", type="documentNo", fixed="left", minWidth=180),
        @Field(area="list", path="doc_date", label="日期", type="date"),
        @Field(area="list", path="approve_status", label="审核状态", type="status"),
        @Field(area="header", path="doc_no", label="单号", type="text"),
        @Field(area="header", path="doc_date", label="日期", type="date"),
        @Field(area="header", path="approve_status", label="审核状态", type="status"),
        @Field(area="line", path="stock_in_detail.item_no", label="物料", type="text"),
        @Field(area="line", path="stock_in_detail.business_qty", label="业务数量", type="number"),
        @Field(area="editHeader", path="doc_date", label="单据日期", type="date", required=true),
        @Field(area="editHeader", path="limit_warehouse_no", label="仓库", type="warehouseSelector"),
        @Field(area="editHeader", path="employee_no", label="员工", type="employeeSelector", required=true,
            picker=@Picker(fill={"adminUnitCode=departmentNo"})),
        @Field(area="editHeader", path="department_no", label="部门", type="input", readonly=true),
        @Field(area="editLine", path="stock_in_detail.item_no", label="库存物料", type="itemSelector", required=true, minWidth=200,
            picker=@Picker(source="stock", fill={"warehouseCode=warehouseNo","unitCode=businessUnitNo","lotCode=lotNo","binCode=storageSpacesNo","featureCode=itemFeatureNo"},
                pageSize=10, allowPageSizeChange=false)),
        @Field(area="editLine", path="stock_in_detail.business_qty", label="数量", type="number", required=true, width=170),
        @Field(area="editLine", path="stock_in_detail.warehouse_no", label="仓库", type="input", readonly=true, minWidth=110),
        @Field(area="editLine", path="stock_in_detail.business_unit_no", label="单位", type="input", readonly=true, minWidth=110),
        @Field(area="editLine", path="stock_in_detail.lot_no", label="批号", type="input", readonly=true, minWidth=110),
        @Field(area="editLine", path="stock_in_detail.storage_spaces_no", label="库位", type="input", readonly=true, minWidth=110),
        @Field(area="editLine", path="stock_in_detail.item_feature_no", label="特征码", type="input", readonly=true, minWidth=110)
    })
public final class Issue {}
