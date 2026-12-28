package com.lixin.capability.digiwin.e10.response.po;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10ManualMapping;
import java.math.BigDecimal;
import java.math.BigInteger;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;

/** OAPI_PO_PURCHASE_ARRIVAL Read_0001 response path=PURCHASE_ARRIVAL_D；原始对象/未知字段始终保留，不推定必填。 */
// 特采库存单位数量兼容 JSON 数字和文本，保留 String getter 和原始节点。
@E10ManualMapping("ef1f0d00d7d8b0005586e70789d305cdc32ebb7e617cdb3f1f9710cfd56309c7")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class PurchaseArrivalReadResponseDataPurchaseArrivalD extends E10ObservedRecord {
    /** 序号；外部字段doc_no_seq。 */
    @JsonProperty("doc_no_seq") private final BigInteger docNoSeq;
    /** 商品类型；外部字段item_type。 */
    @JsonProperty("item_type") private final String itemType;
    /** 工程码；外部字段engineering_code。 */
    @JsonProperty("engineering_code") private final String engineeringCode;
    /** 品号；外部字段item_no。 */
    @JsonProperty("item_no") private final String itemNo;
    /** 品名；外部字段item_description。 */
    @JsonProperty("item_description") private final String itemDescription;
    /** 规格；外部字段item_spec。 */
    @JsonProperty("item_spec") private final String itemSpec;
    /** 特征码；外部字段item_feature_no。 */
    @JsonProperty("item_feature_no") private final String itemFeatureNo;
    /** 特征码规格；外部字段feature_no_spec。 */
    @JsonProperty("feature_no_spec") private final String featureNoSpec;
    /** 业务数量；外部字段business_qty。 */
    @JsonProperty("business_qty") private final BigDecimal businessQty;
    /** 业务单位编号；外部字段business_unit_no。 */
    @JsonProperty("business_unit_no") private final String businessUnitNo;
    /** 业务单位名称；外部字段business_unit_name。 */
    @JsonProperty("business_unit_name") private final String businessUnitName;
    /** 计价数量；外部字段valuation_qty。 */
    @JsonProperty("valuation_qty") private final BigDecimal valuationQty;
    /** 计价单位编号；外部字段valuation_unit_no。 */
    @JsonProperty("valuation_unit_no") private final String valuationUnitNo;
    /** 计价单位名称；外部字段valuation_unit_name。 */
    @JsonProperty("valuation_unit_name") private final String valuationUnitName;
    /** 库存单位数量；外部字段inventory_qty。 */
    @JsonProperty("inventory_qty") private final BigDecimal inventoryQty;
    /** 库存单位编号；外部字段inv_unit_no。 */
    @JsonProperty("inv_unit_no") private final String invUnitNo;
    /** 库存单位名称；外部字段inventory_unit_name。 */
    @JsonProperty("inventory_unit_name") private final String inventoryUnitName;
    /** 第二数量；外部字段second_qty。 */
    @JsonProperty("second_qty") private final BigDecimal secondQty;
    /** 第二单位编号；外部字段second_unit_no。 */
    @JsonProperty("second_unit_no") private final String secondUnitNo;
    /** 第二单位名称；外部字段second_unit_name。 */
    @JsonProperty("second_unit_name") private final String secondUnitName;
    /** 单价；外部字段price。 */
    @JsonProperty("price") private final BigDecimal price;
    /** 折扣率；外部字段discount_rate。 */
    @JsonProperty("discount_rate") private final BigDecimal discountRate;
    /** 折扣后单价；外部字段after_discount_price。 */
    @JsonProperty("after_discount_price") private final BigDecimal afterDiscountPrice;
    /** 折扣额；外部字段discount_amount。 */
    @JsonProperty("discount_amount") private final BigDecimal discountAmount;
    /** 税种编号；外部字段tax_no。 */
    @JsonProperty("tax_no") private final String taxNo;
    /** 税种名称；外部字段tax_name。 */
    @JsonProperty("tax_name") private final String taxName;
    /** 税率；外部字段tax_rate。 */
    @JsonProperty("tax_rate") private final BigDecimal taxRate;
    /** 金额；外部字段amount。 */
    @JsonProperty("amount") private final BigDecimal amount;
    /** 原币未税金额；外部字段trans_curr_not_tax_amount。 */
    @JsonProperty("trans_curr_not_tax_amount") private final BigDecimal transCurrNotTaxAmount;
    /** 原币税额；外部字段trans_curr_tax。 */
    @JsonProperty("trans_curr_tax") private final BigDecimal transCurrTax;
    /** 本币未税金额；外部字段local_curr_not_tax_amount。 */
    @JsonProperty("local_curr_not_tax_amount") private final BigDecimal localCurrNotTaxAmount;
    /** 本币税额；外部字段local_curr_tax。 */
    @JsonProperty("local_curr_tax") private final BigDecimal localCurrTax;
    /** 合格业务数量；外部字段qualified_business_qty。 */
    @JsonProperty("qualified_business_qty") private final BigDecimal qualifiedBusinessQty;
    /** 不合格业务数量；外部字段unqualified_business_qty。 */
    @JsonProperty("unqualified_business_qty") private final BigDecimal unqualifiedBusinessQty;
    /** 检验状态；外部字段qc_status。 */
    @JsonProperty("qc_status") private final String qcStatus;
    /** 允收库存单位数量；外部字段accepted_inventory_unit_qty。 */
    @JsonProperty("accepted_inventory_unit_qty") private final BigDecimal acceptedInventoryUnitQty;
    /** 特采库存单位数量；外部字段accept_deviation_inventory_unit_qty。 */
    @JsonProperty("accept_deviation_inventory_unit_qty") private final String acceptDeviationInventoryUnitQty;
    /** 允收业务数量；外部字段accepted_business_qty。 */
    @JsonProperty("accepted_business_qty") private final BigDecimal acceptedBusinessQty;
    /** 拒收业务数量；外部字段reject_business_qty。 */
    @JsonProperty("reject_business_qty") private final BigDecimal rejectBusinessQty;
    /** 报废业务数量；外部字段scrap_business_qty。 */
    @JsonProperty("scrap_business_qty") private final BigDecimal scrapBusinessQty;
    /** 特采业务数量；外部字段accept_deviation_business_qty。 */
    @JsonProperty("accept_deviation_business_qty") private final BigDecimal acceptDeviationBusinessQty;
    /** 应结算计价数量；外部字段should_settlement_valuation_qty。 */
    @JsonProperty("should_settlement_valuation_qty") private final BigDecimal shouldSettlementValuationQty;
    /** 超期码；外部字段overdue_code。 */
    @JsonProperty("overdue_code") private final Boolean overdueCode;
    /** 入库仓库编号；外部字段stock_in_warehouse_no。 */
    @JsonProperty("stock_in_warehouse_no") private final String stockInWarehouseNo;
    /** 入库仓库名称；外部字段stock_in_warehouse_name。 */
    @JsonProperty("stock_in_warehouse_name") private final String stockInWarehouseName;
    /** 库位编号；外部字段storage_spaces_no。 */
    @JsonProperty("storage_spaces_no") private final String storageSpacesNo;
    /** 库位名称；外部字段storage_spaces_name。 */
    @JsonProperty("storage_spaces_name") private final String storageSpacesName;
    /** 批号；外部字段lot_no。 */
    @JsonProperty("lot_no") private final String lotNo;
    /** 批号说明；外部字段lot_description。 */
    @JsonProperty("lot_description") private final String lotDescription;
    /** 生效日期；外部字段effective_date。 */
    @JsonProperty("effective_date") private final String effectiveDate;
    /** 有效截止日期；外部字段effective_deadline。 */
    @JsonProperty("effective_deadline") private final String effectiveDeadline;
    /** 扣已到货量；外部字段minus_arrival_qty。 */
    @JsonProperty("minus_arrival_qty") private final Boolean minusArrivalQty;
    /** 已退回业务数量；外部字段return_business_qty。 */
    @JsonProperty("return_business_qty") private final BigDecimal returnBusinessQty;
    /** 已入库业务数量；外部字段stock_in_business_qty。 */
    @JsonProperty("stock_in_business_qty") private final BigDecimal stockInBusinessQty;
    /** 入库结束码；外部字段stock_in_close_code。 */
    @JsonProperty("stock_in_close_code") private final String stockInCloseCode;
    /** 已检验业务数量；外部字段inspection_business_qty。 */
    @JsonProperty("inspection_business_qty") private final BigDecimal inspectionBusinessQty;
    /** 已报废业务数量；外部字段scrapped_business_qty。 */
    @JsonProperty("scrapped_business_qty") private final BigDecimal scrappedBusinessQty;
    /** 已判定业务数量；外部字段judge_business_qty。 */
    @JsonProperty("judge_business_qty") private final BigDecimal judgeBusinessQty;
    /** 认可文号；外部字段certificate_no。 */
    @JsonProperty("certificate_no") private final String certificateNo;
    /** 品牌信息；外部字段brand_info。 */
    @JsonProperty("brand_info") private final String brandInfo;
    /** 暂不付款；外部字段freeze_payment。 */
    @JsonProperty("freeze_payment") private final Boolean freezePayment;
    /** 采购类型；外部字段purchase_type。 */
    @JsonProperty("purchase_type") private final String purchaseType;
    /** 工艺编号；外部字段operation_no。 */
    @JsonProperty("operation_no") private final String operationNo;
    /** 工艺名称；外部字段operation_name。 */
    @JsonProperty("operation_name") private final String operationName;
    /** 件数；外部字段qty。 */
    @JsonProperty("qty") private final BigInteger qty;
    /** 备注；外部字段remark。 */
    @JsonProperty("remark") private final String remark;
    /** 已结算计价数量；外部字段settlement_valuation_qty。 */
    @JsonProperty("settlement_valuation_qty") private final BigDecimal settlementValuationQty;
    /** 已结算原币未税金额；外部字段settlement_trans_curr_not_tax_amount。 */
    @JsonProperty("settlement_trans_curr_not_tax_amount") private final BigDecimal settlementTransCurrNotTaxAmount;
    /** 项目编号；外部字段project_no。 */
    @JsonProperty("project_no") private final String projectNo;
    /** 项目名称；外部字段project_name。 */
    @JsonProperty("project_name") private final String projectName;
    /** 已结算原币税额；外部字段settlement_trans_curr_tax。 */
    @JsonProperty("settlement_trans_curr_tax") private final BigDecimal settlementTransCurrTax;
    /** 单身工序；外部字段sub_op_no。 */
    @JsonProperty("sub_op_no") private final String subOpNo;
    /** 检验破坏业务数量；外部字段inspection_damaged_business_qty。 */
    @JsonProperty("inspection_damaged_business_qty") private final BigDecimal inspectionDamagedBusinessQty;
    /** 源单来源类型；外部字段source_doc_type。 */
    @JsonProperty("source_doc_type") private final String sourceDocType;
    /** 源单来源单号；外部字段source_doc_no。 */
    @JsonProperty("source_doc_no") private final String sourceDocNo;
    /** 源单序号；外部字段source_doc_seq。 */
    @JsonProperty("source_doc_seq") private final BigInteger sourceDocSeq;
    /** 源单次序号；外部字段source_doc_sub_seq。 */
    @JsonProperty("source_doc_sub_seq") private final BigInteger sourceDocSubSeq;
    /** 参考单据来源类型；外部字段reference_source_type_key。 */
    @JsonProperty("reference_source_type_key") private final String referenceSourceTypeKey;
    /** 参考单据来源单号；外部字段reference_source_no。 */
    @JsonProperty("reference_source_no") private final String referenceSourceNo;
    /** 源订单号.RTK；外部字段source_order_type。 */
    @JsonProperty("source_order_type") private final String sourceOrderType;
    /** 源订单单号；外部字段source_order_no。 */
    @JsonProperty("source_order_no") private final String sourceOrderNo;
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

    private PurchaseArrivalReadResponseDataPurchaseArrivalD(JsonNode node) {
        super(node);
        docNoSeq = exchangeInteger("doc_no_seq");
        itemType = text("item_type");
        engineeringCode = text("engineering_code");
        itemNo = text("item_no");
        itemDescription = text("item_description");
        itemSpec = text("item_spec");
        itemFeatureNo = text("item_feature_no");
        featureNoSpec = text("feature_no_spec");
        businessQty = exchangeDecimal("business_qty");
        businessUnitNo = text("business_unit_no");
        businessUnitName = text("business_unit_name");
        valuationQty = exchangeDecimal("valuation_qty");
        valuationUnitNo = text("valuation_unit_no");
        valuationUnitName = text("valuation_unit_name");
        inventoryQty = exchangeDecimal("inventory_qty");
        invUnitNo = text("inv_unit_no");
        inventoryUnitName = text("inventory_unit_name");
        secondQty = exchangeDecimal("second_qty");
        secondUnitNo = text("second_unit_no");
        secondUnitName = text("second_unit_name");
        price = exchangeDecimal("price");
        discountRate = exchangeDecimal("discount_rate");
        afterDiscountPrice = exchangeDecimal("after_discount_price");
        discountAmount = exchangeDecimal("discount_amount");
        taxNo = text("tax_no");
        taxName = text("tax_name");
        taxRate = exchangeDecimal("tax_rate");
        amount = exchangeDecimal("amount");
        transCurrNotTaxAmount = exchangeDecimal("trans_curr_not_tax_amount");
        transCurrTax = exchangeDecimal("trans_curr_tax");
        localCurrNotTaxAmount = exchangeDecimal("local_curr_not_tax_amount");
        localCurrTax = exchangeDecimal("local_curr_tax");
        qualifiedBusinessQty = exchangeDecimal("qualified_business_qty");
        unqualifiedBusinessQty = exchangeDecimal("unqualified_business_qty");
        qcStatus = text("qc_status");
        acceptedInventoryUnitQty = exchangeDecimal("accepted_inventory_unit_qty");
        acceptDeviationInventoryUnitQty = numberText("accept_deviation_inventory_unit_qty");
        acceptedBusinessQty = exchangeDecimal("accepted_business_qty");
        rejectBusinessQty = exchangeDecimal("reject_business_qty");
        scrapBusinessQty = exchangeDecimal("scrap_business_qty");
        acceptDeviationBusinessQty = exchangeDecimal("accept_deviation_business_qty");
        shouldSettlementValuationQty = exchangeDecimal("should_settlement_valuation_qty");
        overdueCode = exchangeBool("overdue_code");
        stockInWarehouseNo = text("stock_in_warehouse_no");
        stockInWarehouseName = text("stock_in_warehouse_name");
        storageSpacesNo = text("storage_spaces_no");
        storageSpacesName = text("storage_spaces_name");
        lotNo = text("lot_no");
        lotDescription = text("lot_description");
        effectiveDate = text("effective_date");
        effectiveDeadline = text("effective_deadline");
        minusArrivalQty = exchangeBool("minus_arrival_qty");
        returnBusinessQty = exchangeDecimal("return_business_qty");
        stockInBusinessQty = exchangeDecimal("stock_in_business_qty");
        stockInCloseCode = text("stock_in_close_code");
        inspectionBusinessQty = exchangeDecimal("inspection_business_qty");
        scrappedBusinessQty = exchangeDecimal("scrapped_business_qty");
        judgeBusinessQty = exchangeDecimal("judge_business_qty");
        certificateNo = text("certificate_no");
        brandInfo = text("brand_info");
        freezePayment = exchangeBool("freeze_payment");
        purchaseType = text("purchase_type");
        operationNo = text("operation_no");
        operationName = text("operation_name");
        qty = exchangeInteger("qty");
        remark = text("remark");
        settlementValuationQty = exchangeDecimal("settlement_valuation_qty");
        settlementTransCurrNotTaxAmount = exchangeDecimal("settlement_trans_curr_not_tax_amount");
        projectNo = text("project_no");
        projectName = text("project_name");
        settlementTransCurrTax = exchangeDecimal("settlement_trans_curr_tax");
        subOpNo = text("sub_op_no");
        inspectionDamagedBusinessQty = exchangeDecimal("inspection_damaged_business_qty");
        sourceDocType = text("source_doc_type");
        sourceDocNo = text("source_doc_no");
        sourceDocSeq = exchangeInteger("source_doc_seq");
        sourceDocSubSeq = exchangeInteger("source_doc_sub_seq");
        referenceSourceTypeKey = text("reference_source_type_key");
        referenceSourceNo = text("reference_source_no");
        sourceOrderType = text("source_order_type");
        sourceOrderNo = text("source_order_no");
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
    }

    /** 从单个原始对象构造只读视图；不触发HTTP。 */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static PurchaseArrivalReadResponseDataPurchaseArrivalD from(JsonNode node) { return new PurchaseArrivalReadResponseDataPurchaseArrivalD(node); }

    /** 读取序号（doc_no_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getDocNoSeq() { return docNoSeq; }

    /** 读取商品类型（item_type）；缺失/null和未知字段可由getSource区分。 */
    public String getItemType() { return itemType; }

    /** 读取工程码（engineering_code）；缺失/null和未知字段可由getSource区分。 */
    public String getEngineeringCode() { return engineeringCode; }

    /** 读取品号（item_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemNo() { return itemNo; }

    /** 读取品名（item_description）；缺失/null和未知字段可由getSource区分。 */
    public String getItemDescription() { return itemDescription; }

    /** 读取规格（item_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemSpec() { return itemSpec; }

    /** 读取特征码（item_feature_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureNo() { return itemFeatureNo; }

    /** 读取特征码规格（feature_no_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getFeatureNoSpec() { return featureNoSpec; }

    /** 读取业务数量（business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getBusinessQty() { return businessQty; }

    /** 读取业务单位编号（business_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getBusinessUnitNo() { return businessUnitNo; }

    /** 读取业务单位名称（business_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getBusinessUnitName() { return businessUnitName; }

    /** 读取计价数量（valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getValuationQty() { return valuationQty; }

    /** 读取计价单位编号（valuation_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getValuationUnitNo() { return valuationUnitNo; }

    /** 读取计价单位名称（valuation_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getValuationUnitName() { return valuationUnitName; }

    /** 读取库存单位数量（inventory_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getInventoryQty() { return inventoryQty; }

    /** 读取库存单位编号（inv_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getInvUnitNo() { return invUnitNo; }

    /** 读取库存单位名称（inventory_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getInventoryUnitName() { return inventoryUnitName; }

    /** 读取第二数量（second_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSecondQty() { return secondQty; }

    /** 读取第二单位编号（second_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSecondUnitNo() { return secondUnitNo; }

    /** 读取第二单位名称（second_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSecondUnitName() { return secondUnitName; }

    /** 读取单价（price）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getPrice() { return price; }

    /** 读取折扣率（discount_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getDiscountRate() { return discountRate; }

    /** 读取折扣后单价（after_discount_price）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAfterDiscountPrice() { return afterDiscountPrice; }

    /** 读取折扣额（discount_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getDiscountAmount() { return discountAmount; }

    /** 读取税种编号（tax_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxNo() { return taxNo; }

    /** 读取税种名称（tax_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxName() { return taxName; }

    /** 读取税率（tax_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTaxRate() { return taxRate; }

    /** 读取金额（amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAmount() { return amount; }

    /** 读取原币未税金额（trans_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTransCurrNotTaxAmount() { return transCurrNotTaxAmount; }

    /** 读取原币税额（trans_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTransCurrTax() { return transCurrTax; }

    /** 读取本币未税金额（local_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getLocalCurrNotTaxAmount() { return localCurrNotTaxAmount; }

    /** 读取本币税额（local_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getLocalCurrTax() { return localCurrTax; }

    /** 读取合格业务数量（qualified_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getQualifiedBusinessQty() { return qualifiedBusinessQty; }

    /** 读取不合格业务数量（unqualified_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUnqualifiedBusinessQty() { return unqualifiedBusinessQty; }

    /** 读取检验状态（qc_status）；缺失/null和未知字段可由getSource区分。 */
    public String getQcStatus() { return qcStatus; }

    /** 读取允收库存单位数量（accepted_inventory_unit_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAcceptedInventoryUnitQty() { return acceptedInventoryUnitQty; }

    /** 读取特采库存单位数量（accept_deviation_inventory_unit_qty）；缺失/null和未知字段可由getSource区分。 */
    public String getAcceptDeviationInventoryUnitQty() { return acceptDeviationInventoryUnitQty; }

    /** 读取允收业务数量（accepted_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAcceptedBusinessQty() { return acceptedBusinessQty; }

    /** 读取拒收业务数量（reject_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getRejectBusinessQty() { return rejectBusinessQty; }

    /** 读取报废业务数量（scrap_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getScrapBusinessQty() { return scrapBusinessQty; }

    /** 读取特采业务数量（accept_deviation_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAcceptDeviationBusinessQty() { return acceptDeviationBusinessQty; }

    /** 读取应结算计价数量（should_settlement_valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getShouldSettlementValuationQty() { return shouldSettlementValuationQty; }

    /** 读取超期码（overdue_code）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getOverdueCode() { return overdueCode; }

    /** 读取入库仓库编号（stock_in_warehouse_no）；缺失/null和未知字段可由getSource区分。 */
    public String getStockInWarehouseNo() { return stockInWarehouseNo; }

    /** 读取入库仓库名称（stock_in_warehouse_name）；缺失/null和未知字段可由getSource区分。 */
    public String getStockInWarehouseName() { return stockInWarehouseName; }

    /** 读取库位编号（storage_spaces_no）；缺失/null和未知字段可由getSource区分。 */
    public String getStorageSpacesNo() { return storageSpacesNo; }

    /** 读取库位名称（storage_spaces_name）；缺失/null和未知字段可由getSource区分。 */
    public String getStorageSpacesName() { return storageSpacesName; }

    /** 读取批号（lot_no）；缺失/null和未知字段可由getSource区分。 */
    public String getLotNo() { return lotNo; }

    /** 读取批号说明（lot_description）；缺失/null和未知字段可由getSource区分。 */
    public String getLotDescription() { return lotDescription; }

    /** 读取生效日期（effective_date）；缺失/null和未知字段可由getSource区分。 */
    public String getEffectiveDate() { return effectiveDate; }

    /** 读取有效截止日期（effective_deadline）；缺失/null和未知字段可由getSource区分。 */
    public String getEffectiveDeadline() { return effectiveDeadline; }

    /** 读取扣已到货量（minus_arrival_qty）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getMinusArrivalQty() { return minusArrivalQty; }

    /** 读取已退回业务数量（return_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getReturnBusinessQty() { return returnBusinessQty; }

    /** 读取已入库业务数量（stock_in_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getStockInBusinessQty() { return stockInBusinessQty; }

    /** 读取入库结束码（stock_in_close_code）；缺失/null和未知字段可由getSource区分。 */
    public String getStockInCloseCode() { return stockInCloseCode; }

    /** 读取已检验业务数量（inspection_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getInspectionBusinessQty() { return inspectionBusinessQty; }

    /** 读取已报废业务数量（scrapped_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getScrappedBusinessQty() { return scrappedBusinessQty; }

    /** 读取已判定业务数量（judge_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getJudgeBusinessQty() { return judgeBusinessQty; }

    /** 读取认可文号（certificate_no）；缺失/null和未知字段可由getSource区分。 */
    public String getCertificateNo() { return certificateNo; }

    /** 读取品牌信息（brand_info）；缺失/null和未知字段可由getSource区分。 */
    public String getBrandInfo() { return brandInfo; }

    /** 读取暂不付款（freeze_payment）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getFreezePayment() { return freezePayment; }

    /** 读取采购类型（purchase_type）；缺失/null和未知字段可由getSource区分。 */
    public String getPurchaseType() { return purchaseType; }

    /** 读取工艺编号（operation_no）；缺失/null和未知字段可由getSource区分。 */
    public String getOperationNo() { return operationNo; }

    /** 读取工艺名称（operation_name）；缺失/null和未知字段可由getSource区分。 */
    public String getOperationName() { return operationName; }

    /** 读取件数（qty）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getQty() { return qty; }

    /** 读取备注（remark）；缺失/null和未知字段可由getSource区分。 */
    public String getRemark() { return remark; }

    /** 读取已结算计价数量（settlement_valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSettlementValuationQty() { return settlementValuationQty; }

    /** 读取已结算原币未税金额（settlement_trans_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSettlementTransCurrNotTaxAmount() { return settlementTransCurrNotTaxAmount; }

    /** 读取项目编号（project_no）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectNo() { return projectNo; }

    /** 读取项目名称（project_name）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectName() { return projectName; }

    /** 读取已结算原币税额（settlement_trans_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSettlementTransCurrTax() { return settlementTransCurrTax; }

    /** 读取单身工序（sub_op_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSubOpNo() { return subOpNo; }

    /** 读取检验破坏业务数量（inspection_damaged_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getInspectionDamagedBusinessQty() { return inspectionDamagedBusinessQty; }

    /** 读取源单来源类型（source_doc_type）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocType() { return sourceDocType; }

    /** 读取源单来源单号（source_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocNo() { return sourceDocNo; }

    /** 读取源单序号（source_doc_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceDocSeq() { return sourceDocSeq; }

    /** 读取源单次序号（source_doc_sub_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceDocSubSeq() { return sourceDocSubSeq; }

    /** 读取参考单据来源类型（reference_source_type_key）；缺失/null和未知字段可由getSource区分。 */
    public String getReferenceSourceTypeKey() { return referenceSourceTypeKey; }

    /** 读取参考单据来源单号（reference_source_no）；缺失/null和未知字段可由getSource区分。 */
    public String getReferenceSourceNo() { return referenceSourceNo; }

    /** 读取源订单号.RTK（source_order_type）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceOrderType() { return sourceOrderType; }

    /** 读取源订单单号（source_order_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceOrderNo() { return sourceOrderNo; }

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

}
