package com.lixin.capability.digiwin.e10.response.po;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10ManualMapping;
import java.math.BigDecimal;
import java.math.BigInteger;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import java.util.List;

/** OAPI_PO_PURCHASE_ORDER Read_0001 response path=PURCHASE_ORDER_D；原始对象/未知字段始终保留，不推定必填。 */
// Read_0001 直供字段未声明 JSON 类型，实测为布尔值，保留原文本接口。
@E10ManualMapping("69432ee3c589f103239f549bff3b84c8dd5ec55506e8ad8405d015a2abc90d3d")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class PurchaseOrderReadResponseDataPurchaseOrderD extends E10ObservedRecord {
    /** 品名；外部字段item_name。 */
    @JsonProperty("item_name") private final String itemName;
    /** 工程码；外部字段engineering_code。 */
    @JsonProperty("engineering_code") private final String engineeringCode;
    /** 品号；外部字段item。 */
    @JsonProperty("item") private final String item;
    /** 规格；外部字段item_spec。 */
    @JsonProperty("item_spec") private final String itemSpec;
    /** 商品类型；外部字段item_type。 */
    @JsonProperty("item_type") private final String itemType;
    /** 序号；外部字段doc_no_seq。 */
    @JsonProperty("doc_no_seq") private final BigInteger docNoSeq;
    /** 特征码.特征码；外部字段item_feature_no。 */
    @JsonProperty("item_feature_no") private final String itemFeatureNo;
    /** 特征码.规格；外部字段item_feature_spec。 */
    @JsonProperty("item_feature_spec") private final String itemFeatureSpec;
    /** 品号.图号；外部字段drawing_no。 */
    @JsonProperty("drawing_no") private final String drawingNo;
    /** 业务数量；外部字段business_qty。 */
    @JsonProperty("business_qty") private final BigDecimal businessQty;
    /** 业务单位编号；外部字段unit_no。 */
    @JsonProperty("unit_no") private final String unitNo;
    /** 业务单位名称；外部字段unit_name。 */
    @JsonProperty("unit_name") private final String unitName;
    /** 计价数量；外部字段valuation_qty。 */
    @JsonProperty("valuation_qty") private final BigDecimal valuationQty;
    /** 库存单位数量；外部字段inventory_qty。 */
    @JsonProperty("inventory_qty") private final BigDecimal inventoryQty;
    /** 计价单位编号；外部字段valuation_unit_no。 */
    @JsonProperty("valuation_unit_no") private final String valuationUnitNo;
    /** 计价单位名称；外部字段valuation_unit_name。 */
    @JsonProperty("valuation_unit_name") private final String valuationUnitName;
    /** 单价；外部字段price。 */
    @JsonProperty("price") private final BigDecimal price;
    /** 金额；外部字段amount。 */
    @JsonProperty("amount") private final BigDecimal amount;
    /** 折扣额；外部字段discount_amount。 */
    @JsonProperty("discount_amount") private final BigDecimal discountAmount;
    /** 折扣率；外部字段discount_rate。 */
    @JsonProperty("discount_rate") private final BigDecimal discountRate;
    /** 折扣后单价；外部字段discount_price。 */
    @JsonProperty("discount_price") private final BigDecimal discountPrice;
    /** 多交期；外部字段multi_delivery_date。 */
    @JsonProperty("multi_delivery_date") private final Boolean multiDeliveryDate;
    /** 预到货日；外部字段plan_arrival_date。 */
    @JsonProperty("plan_arrival_date") private final String planArrivalDate;
    /** 本币未税金额；外部字段local_curr_not_tax_amount。 */
    @JsonProperty("local_curr_not_tax_amount") private final BigDecimal localCurrNotTaxAmount;
    /** 原币未税金额；外部字段trans_curr_not_tax_amount。 */
    @JsonProperty("trans_curr_not_tax_amount") private final BigDecimal transCurrNotTaxAmount;
    /** 税种编号；外部字段tax_no。 */
    @JsonProperty("tax_no") private final String taxNo;
    /** 税种名称；外部字段tax_name。 */
    @JsonProperty("tax_name") private final String taxName;
    /** 税率；外部字段tax_rate。 */
    @JsonProperty("tax_rate") private final BigDecimal taxRate;
    /** 原币税额；外部字段trans_curr_tax。 */
    @JsonProperty("trans_curr_tax") private final BigDecimal transCurrTax;
    /** 直供；外部字段direct_supply。 */
    @JsonProperty("direct_supply") private final String directSupply;
    /** 采购类型；外部字段purchase_type。 */
    @JsonProperty("purchase_type") private final String purchaseType;
    /** 认可文号；外部字段certification_no。 */
    @JsonProperty("certification_no") private final String certificationNo;
    /** 品牌信息；外部字段brand_info。 */
    @JsonProperty("brand_info") private final String brandInfo;
    /** 工艺编号；外部字段operation_no。 */
    @JsonProperty("operation_no") private final String operationNo;
    /** 工艺名称；外部字段operation_name。 */
    @JsonProperty("operation_name") private final String operationName;
    /** 已冲减计价数量；外部字段offset_valuation_qty。 */
    @JsonProperty("offset_valuation_qty") private final BigDecimal offsetValuationQty;
    /** 件数；外部字段pieces。 */
    @JsonProperty("pieces") private final BigInteger pieces;
    /** 预结算计价数量；外部字段pre_settlement_valuation_qty。 */
    @JsonProperty("pre_settlement_valuation_qty") private final BigDecimal preSettlementValuationQty;
    /** 需结算已入库计价数量；外部字段need_settlement_stock_valuation_qty。 */
    @JsonProperty("need_settlement_stock_valuation_qty") private final BigDecimal needSettlementStockValuationQty;
    /** 已结算计价数量；外部字段settlement_valuation_qty。 */
    @JsonProperty("settlement_valuation_qty") private final BigDecimal settlementValuationQty;
    /** 备注意见；外部字段remark。 */
    @JsonProperty("remark") private final String remark;
    /** APS单号；外部字段aps_doc_no。 */
    @JsonProperty("aps_doc_no") private final String apsDocNo;
    /** 项目.项目编号；外部字段project_code。 */
    @JsonProperty("project_code") private final String projectCode;
    /** 项目.项目名称；外部字段project_name。 */
    @JsonProperty("project_name") private final String projectName;
    /** 库存单位编号；外部字段inv_unit_no。 */
    @JsonProperty("inv_unit_no") private final String invUnitNo;
    /** 库存单位名称；外部字段inventory_unit_name。 */
    @JsonProperty("inventory_unit_name") private final String inventoryUnitName;
    /** 第二数量；外部字段second_unit_qty。 */
    @JsonProperty("second_unit_qty") private final BigDecimal secondUnitQty;
    /** 本币税额；外部字段local_curr_tax。 */
    @JsonProperty("local_curr_tax") private final BigDecimal localCurrTax;
    /** 自定义字段0；外部字段udf001。 */
    @JsonProperty("udf001") private final BigDecimal udf001;
    /** 自定义字段1；外部字段udf002。 */
    @JsonProperty("udf002") private final BigDecimal udf002;
    /** 自定义字段2；外部字段udf003。 */
    @JsonProperty("udf003") private final BigDecimal udf003;
    /** 自定义字段3；外部字段udf011。 */
    @JsonProperty("udf011") private final BigDecimal udf011;
    /** 自定义字段4；外部字段udf012。 */
    @JsonProperty("udf012") private final BigDecimal udf012;
    /** 自定义字段5；外部字段udf013。 */
    @JsonProperty("udf013") private final BigDecimal udf013;
    /** 自定义字段6；外部字段udf021。 */
    @JsonProperty("udf021") private final String udf021;
    /** 自定义字段7；外部字段udf022。 */
    @JsonProperty("udf022") private final String udf022;
    /** 自定义字段8；外部字段udf023。 */
    @JsonProperty("udf023") private final String udf023;
    /** 自定义字段9；外部字段udf024。 */
    @JsonProperty("udf024") private final String udf024;
    /** 自定义字段10；外部字段udf025。 */
    @JsonProperty("udf025") private final String udf025;
    /** 自定义字段11；外部字段udf026。 */
    @JsonProperty("udf026") private final String udf026;
    /** 自定义字段12；外部字段udf041。 */
    @JsonProperty("udf041") private final String udf041;
    /** 自定义字段13；外部字段udf042。 */
    @JsonProperty("udf042") private final String udf042;
    /** 来源单据；外部字段source_doc_type。 */
    @JsonProperty("source_doc_type") private final String sourceDocType;
    /** 来源单号；外部字段source_doc_no。 */
    @JsonProperty("source_doc_no") private final String sourceDocNo;
    /** 工序；外部字段operation_seq。 */
    @JsonProperty("operation_seq") private final String operationSeq;
    /** 来源序号；外部字段source_seq。 */
    @JsonProperty("source_seq") private final BigInteger sourceSeq;
    /** 来源次序号；外部字段source_sub_seq。 */
    @JsonProperty("source_sub_seq") private final BigInteger sourceSubSeq;
    /** 品号描述；外部字段item_desc。 */
    @JsonProperty("item_desc") private final String itemDesc;
    /** 收货信息；外部字段purchase_receipt_info。 */
    @JsonProperty("purchase_receipt_info") private final List<PurchaseOrderReadResponseDataPurchaseOrderDPurchaseOrderSd> purchaseReceiptInfo;

    private PurchaseOrderReadResponseDataPurchaseOrderD(JsonNode node) {
        super(node);
        itemName = text("item_name");
        engineeringCode = text("engineering_code");
        item = text("item");
        itemSpec = text("item_spec");
        itemType = text("item_type");
        docNoSeq = exchangeInteger("doc_no_seq");
        itemFeatureNo = text("item_feature_no");
        itemFeatureSpec = text("item_feature_spec");
        drawingNo = text("drawing_no");
        businessQty = exchangeDecimal("business_qty");
        unitNo = text("unit_no");
        unitName = text("unit_name");
        valuationQty = exchangeDecimal("valuation_qty");
        inventoryQty = exchangeDecimal("inventory_qty");
        valuationUnitNo = text("valuation_unit_no");
        valuationUnitName = text("valuation_unit_name");
        price = exchangeDecimal("price");
        amount = exchangeDecimal("amount");
        discountAmount = exchangeDecimal("discount_amount");
        discountRate = exchangeDecimal("discount_rate");
        discountPrice = exchangeDecimal("discount_price");
        multiDeliveryDate = exchangeBool("multi_delivery_date");
        planArrivalDate = text("plan_arrival_date");
        localCurrNotTaxAmount = exchangeDecimal("local_curr_not_tax_amount");
        transCurrNotTaxAmount = exchangeDecimal("trans_curr_not_tax_amount");
        taxNo = text("tax_no");
        taxName = text("tax_name");
        taxRate = exchangeDecimal("tax_rate");
        transCurrTax = exchangeDecimal("trans_curr_tax");
        directSupply = booleanText("direct_supply");
        purchaseType = text("purchase_type");
        certificationNo = text("certification_no");
        brandInfo = text("brand_info");
        operationNo = text("operation_no");
        operationName = text("operation_name");
        offsetValuationQty = exchangeDecimal("offset_valuation_qty");
        pieces = exchangeInteger("pieces");
        preSettlementValuationQty = exchangeDecimal("pre_settlement_valuation_qty");
        needSettlementStockValuationQty = exchangeDecimal("need_settlement_stock_valuation_qty");
        settlementValuationQty = exchangeDecimal("settlement_valuation_qty");
        remark = text("remark");
        apsDocNo = text("aps_doc_no");
        projectCode = text("project_code");
        projectName = text("project_name");
        invUnitNo = text("inv_unit_no");
        inventoryUnitName = text("inventory_unit_name");
        secondUnitQty = exchangeDecimal("second_unit_qty");
        localCurrTax = exchangeDecimal("local_curr_tax");
        udf001 = exchangeDecimal("udf001");
        udf002 = exchangeDecimal("udf002");
        udf003 = exchangeDecimal("udf003");
        udf011 = exchangeDecimal("udf011");
        udf012 = exchangeDecimal("udf012");
        udf013 = exchangeDecimal("udf013");
        udf021 = text("udf021");
        udf022 = text("udf022");
        udf023 = text("udf023");
        udf024 = text("udf024");
        udf025 = text("udf025");
        udf026 = text("udf026");
        udf041 = text("udf041");
        udf042 = text("udf042");
        sourceDocType = text("source_doc_type");
        sourceDocNo = text("source_doc_no");
        operationSeq = text("operation_seq");
        sourceSeq = exchangeInteger("source_seq");
        sourceSubSeq = exchangeInteger("source_sub_seq");
        itemDesc = text("item_desc");
        purchaseReceiptInfo = records("purchase_receipt_info", PurchaseOrderReadResponseDataPurchaseOrderDPurchaseOrderSd::from);
    }

    /** 从单个原始对象构造只读视图；不触发HTTP。 */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static PurchaseOrderReadResponseDataPurchaseOrderD from(JsonNode node) { return new PurchaseOrderReadResponseDataPurchaseOrderD(node); }

    /** 读取品名（item_name）；缺失/null和未知字段可由getSource区分。 */
    public String getItemName() { return itemName; }

    /** 读取工程码（engineering_code）；缺失/null和未知字段可由getSource区分。 */
    public String getEngineeringCode() { return engineeringCode; }

    /** 读取品号（item）；缺失/null和未知字段可由getSource区分。 */
    public String getItem() { return item; }

    /** 读取规格（item_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemSpec() { return itemSpec; }

    /** 读取商品类型（item_type）；缺失/null和未知字段可由getSource区分。 */
    public String getItemType() { return itemType; }

    /** 读取序号（doc_no_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getDocNoSeq() { return docNoSeq; }

    /** 读取特征码.特征码（item_feature_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureNo() { return itemFeatureNo; }

    /** 读取特征码.规格（item_feature_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureSpec() { return itemFeatureSpec; }

    /** 读取品号.图号（drawing_no）；缺失/null和未知字段可由getSource区分。 */
    public String getDrawingNo() { return drawingNo; }

    /** 读取业务数量（business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getBusinessQty() { return businessQty; }

    /** 读取业务单位编号（unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getUnitNo() { return unitNo; }

    /** 读取业务单位名称（unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getUnitName() { return unitName; }

    /** 读取计价数量（valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getValuationQty() { return valuationQty; }

    /** 读取库存单位数量（inventory_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getInventoryQty() { return inventoryQty; }

    /** 读取计价单位编号（valuation_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getValuationUnitNo() { return valuationUnitNo; }

    /** 读取计价单位名称（valuation_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getValuationUnitName() { return valuationUnitName; }

    /** 读取单价（price）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getPrice() { return price; }

    /** 读取金额（amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAmount() { return amount; }

    /** 读取折扣额（discount_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getDiscountAmount() { return discountAmount; }

    /** 读取折扣率（discount_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getDiscountRate() { return discountRate; }

    /** 读取折扣后单价（discount_price）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getDiscountPrice() { return discountPrice; }

    /** 读取多交期（multi_delivery_date）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getMultiDeliveryDate() { return multiDeliveryDate; }

    /** 读取预到货日（plan_arrival_date）；缺失/null和未知字段可由getSource区分。 */
    public String getPlanArrivalDate() { return planArrivalDate; }

    /** 读取本币未税金额（local_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getLocalCurrNotTaxAmount() { return localCurrNotTaxAmount; }

    /** 读取原币未税金额（trans_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTransCurrNotTaxAmount() { return transCurrNotTaxAmount; }

    /** 读取税种编号（tax_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxNo() { return taxNo; }

    /** 读取税种名称（tax_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxName() { return taxName; }

    /** 读取税率（tax_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTaxRate() { return taxRate; }

    /** 读取原币税额（trans_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTransCurrTax() { return transCurrTax; }

    /** 读取直供（direct_supply）；缺失/null和未知字段可由getSource区分。 */
    public String getDirectSupply() { return directSupply; }

    /** 读取采购类型（purchase_type）；缺失/null和未知字段可由getSource区分。 */
    public String getPurchaseType() { return purchaseType; }

    /** 读取认可文号（certification_no）；缺失/null和未知字段可由getSource区分。 */
    public String getCertificationNo() { return certificationNo; }

    /** 读取品牌信息（brand_info）；缺失/null和未知字段可由getSource区分。 */
    public String getBrandInfo() { return brandInfo; }

    /** 读取工艺编号（operation_no）；缺失/null和未知字段可由getSource区分。 */
    public String getOperationNo() { return operationNo; }

    /** 读取工艺名称（operation_name）；缺失/null和未知字段可由getSource区分。 */
    public String getOperationName() { return operationName; }

    /** 读取已冲减计价数量（offset_valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getOffsetValuationQty() { return offsetValuationQty; }

    /** 读取件数（pieces）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getPieces() { return pieces; }

    /** 读取预结算计价数量（pre_settlement_valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getPreSettlementValuationQty() { return preSettlementValuationQty; }

    /** 读取需结算已入库计价数量（need_settlement_stock_valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getNeedSettlementStockValuationQty() { return needSettlementStockValuationQty; }

    /** 读取已结算计价数量（settlement_valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSettlementValuationQty() { return settlementValuationQty; }

    /** 读取备注意见（remark）；缺失/null和未知字段可由getSource区分。 */
    public String getRemark() { return remark; }

    /** 读取APS单号（aps_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getApsDocNo() { return apsDocNo; }

    /** 读取项目.项目编号（project_code）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectCode() { return projectCode; }

    /** 读取项目.项目名称（project_name）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectName() { return projectName; }

    /** 读取库存单位编号（inv_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getInvUnitNo() { return invUnitNo; }

    /** 读取库存单位名称（inventory_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getInventoryUnitName() { return inventoryUnitName; }

    /** 读取第二数量（second_unit_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSecondUnitQty() { return secondUnitQty; }

    /** 读取本币税额（local_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getLocalCurrTax() { return localCurrTax; }

    /** 读取自定义字段0（udf001）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUdf001() { return udf001; }

    /** 读取自定义字段1（udf002）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUdf002() { return udf002; }

    /** 读取自定义字段2（udf003）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUdf003() { return udf003; }

    /** 读取自定义字段3（udf011）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUdf011() { return udf011; }

    /** 读取自定义字段4（udf012）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUdf012() { return udf012; }

    /** 读取自定义字段5（udf013）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUdf013() { return udf013; }

    /** 读取自定义字段6（udf021）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf021() { return udf021; }

    /** 读取自定义字段7（udf022）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf022() { return udf022; }

    /** 读取自定义字段8（udf023）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf023() { return udf023; }

    /** 读取自定义字段9（udf024）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf024() { return udf024; }

    /** 读取自定义字段10（udf025）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf025() { return udf025; }

    /** 读取自定义字段11（udf026）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf026() { return udf026; }

    /** 读取自定义字段12（udf041）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf041() { return udf041; }

    /** 读取自定义字段13（udf042）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf042() { return udf042; }

    /** 读取来源单据（source_doc_type）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocType() { return sourceDocType; }

    /** 读取来源单号（source_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocNo() { return sourceDocNo; }

    /** 读取工序（operation_seq）；缺失/null和未知字段可由getSource区分。 */
    public String getOperationSeq() { return operationSeq; }

    /** 读取来源序号（source_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceSeq() { return sourceSeq; }

    /** 读取来源次序号（source_sub_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceSubSeq() { return sourceSubSeq; }

    /** 读取品号描述（item_desc）；缺失/null和未知字段可由getSource区分。 */
    public String getItemDesc() { return itemDesc; }

    /** 读取收货信息（purchase_receipt_info）；缺失/null和未知字段可由getSource区分。 */
    public List<PurchaseOrderReadResponseDataPurchaseOrderDPurchaseOrderSd> getPurchaseReceiptInfo() { return purchaseReceiptInfo; }

}
