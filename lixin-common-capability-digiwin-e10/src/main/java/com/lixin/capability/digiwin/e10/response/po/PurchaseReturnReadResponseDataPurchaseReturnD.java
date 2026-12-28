package com.lixin.capability.digiwin.e10.response.po;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10ManualMapping;
import java.math.BigDecimal;
import java.math.BigInteger;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;

/** OAPI_PO_PURCHASE_RETURN Read_0001 response path=PURCHASE_RETURN_D；原始对象/未知字段始终保留，不推定必填。 */
// 退货明细的件数、出库数量和结算金额可为数字，扣已入库量可为布尔值。
@E10ManualMapping("a2fc4637500d23e6a78daf34014f6c4d27f6abd881d175c284f24745fca0c03b")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class PurchaseReturnReadResponseDataPurchaseReturnD extends E10ObservedRecord {
    /** 序号；外部字段doc_no_seq。 */
    @JsonProperty("doc_no_seq") private final BigInteger docNoSeq;
    /** 品名；外部字段item_description。 */
    @JsonProperty("item_description") private final String itemDescription;
    /** 规格；外部字段item_spec。 */
    @JsonProperty("item_spec") private final String itemSpec;
    /** 商品类型；外部字段item_type。 */
    @JsonProperty("item_type") private final String itemType;
    /** 包装数量描述；外部字段packing_qty。 */
    @JsonProperty("packing_qty") private final String packingQty;
    /** 件数；外部字段number_of_pieces。 */
    @JsonProperty("number_of_pieces") private final String numberOfPieces;
    /** 库存单位数量；外部字段inventory_qty。 */
    @JsonProperty("inventory_qty") private final BigDecimal inventoryQty;
    /** 第二数量；外部字段second_qty。 */
    @JsonProperty("second_qty") private final BigDecimal secondQty;
    /** 计价数量；外部字段valuation_qty。 */
    @JsonProperty("valuation_qty") private final BigDecimal valuationQty;
    /** 单价；外部字段price。 */
    @JsonProperty("price") private final BigDecimal price;
    /** 折扣率；外部字段discount_rate。 */
    @JsonProperty("discount_rate") private final BigDecimal discountRate;
    /** 折扣后单价；外部字段after_discount_price。 */
    @JsonProperty("after_discount_price") private final BigDecimal afterDiscountPrice;
    /** 税率；外部字段tax_rate。 */
    @JsonProperty("tax_rate") private final BigDecimal taxRate;
    /** 原币未税金额；外部字段trans_curr_not_tax_amount。 */
    @JsonProperty("trans_curr_not_tax_amount") private final BigDecimal transCurrNotTaxAmount;
    /** 原币税额；外部字段trans_curr_tax。 */
    @JsonProperty("trans_curr_tax") private final BigDecimal transCurrTax;
    /** 本币未税金额；外部字段local_curr_not_tax_amount。 */
    @JsonProperty("local_curr_not_tax_amount") private final BigDecimal localCurrNotTaxAmount;
    /** 本币税额；外部字段local_curr_tax。 */
    @JsonProperty("local_curr_tax") private final BigDecimal localCurrTax;
    /** 折扣额；外部字段discount_amount。 */
    @JsonProperty("discount_amount") private final BigDecimal discountAmount;
    /** 金额；外部字段amount。 */
    @JsonProperty("amount") private final BigDecimal amount;
    /** 备注；外部字段remark。 */
    @JsonProperty("remark") private final String remark;
    /** 扣已入库量；外部字段minus_stock_in_qty。 */
    @JsonProperty("minus_stock_in_qty") private final String minusStockInQty;
    /** 出库结束码；外部字段stock_out_close_code。 */
    @JsonProperty("stock_out_close_code") private final String stockOutCloseCode;
    /** 已出库业务数量；外部字段stock_out_business_qty。 */
    @JsonProperty("stock_out_business_qty") private final String stockOutBusinessQty;
    /** 采购类型；外部字段purchase_type。 */
    @JsonProperty("purchase_type") private final String purchaseType;
    /** 已结算本币未税金额；外部字段settlement_local_curr_not_tax_amount。 */
    @JsonProperty("settlement_local_curr_not_tax_amount") private final String settlementLocalCurrNotTaxAmount;
    /** 结算状态；外部字段settlement_status。 */
    @JsonProperty("settlement_status") private final String settlementStatus;
    /** 已结算本币税额；外部字段settlement_local_curr_tax。 */
    @JsonProperty("settlement_local_curr_tax") private final String settlementLocalCurrTax;
    /** 业务数量；外部字段business_qty。 */
    @JsonProperty("business_qty") private final BigDecimal businessQty;
    /** 已结算原币未税金额；外部字段settlement_trans_curr_not_tax_amount。 */
    @JsonProperty("settlement_trans_curr_not_tax_amount") private final String settlementTransCurrNotTaxAmount;
    /** 已结算原币税额；外部字段settlement_trans_curr_tax。 */
    @JsonProperty("settlement_trans_curr_tax") private final String settlementTransCurrTax;
    /** 单据来源；外部字段source_doc_type_no。 */
    @JsonProperty("source_doc_type_no") private final String sourceDocTypeNo;
    /** 品号；外部字段item_no。 */
    @JsonProperty("item_no") private final String itemNo;
    /** 特征码编号；外部字段item_feature_no。 */
    @JsonProperty("item_feature_no") private final String itemFeatureNo;
    /** 特征码.规格；外部字段item_feature_spec。 */
    @JsonProperty("item_feature_spec") private final String itemFeatureSpec;
    /** 品号.图号；外部字段drawing_no。 */
    @JsonProperty("drawing_no") private final String drawingNo;
    /** 业务单位编号；外部字段business_unit_no。 */
    @JsonProperty("business_unit_no") private final String businessUnitNo;
    /** 业务单位.单位名称；外部字段business_unit_name。 */
    @JsonProperty("business_unit_name") private final String businessUnitName;
    /** 计价单位.单位编号；外部字段valuation_unit_no。 */
    @JsonProperty("valuation_unit_no") private final String valuationUnitNo;
    /** 计价单位.单位名称；外部字段valuation_unit_name。 */
    @JsonProperty("valuation_unit_name") private final String valuationUnitName;
    /** 品号.库存单位.单位编号；外部字段inv_unit_no。 */
    @JsonProperty("inv_unit_no") private final String invUnitNo;
    /** 品号.库存单位.单位名称；外部字段inventory_unit_name。 */
    @JsonProperty("inventory_unit_name") private final String inventoryUnitName;
    /** 品号.第二单位.单位编号；外部字段second_unit_no。 */
    @JsonProperty("second_unit_no") private final String secondUnitNo;
    /** 品号.第二单位.单位名称；外部字段second_unit_name。 */
    @JsonProperty("second_unit_name") private final String secondUnitName;
    /** 包装方式.包装方式；外部字段packing_method。 */
    @JsonProperty("packing_method") private final String packingMethod;
    /** 库位编号；外部字段storage_spaces_no。 */
    @JsonProperty("storage_spaces_no") private final String storageSpacesNo;
    /** 库位.库位说明；外部字段storage_spaces_name。 */
    @JsonProperty("storage_spaces_name") private final String storageSpacesName;
    /** 仓库编号；外部字段warehouse_no。 */
    @JsonProperty("warehouse_no") private final String warehouseNo;
    /** 仓库.仓库名称；外部字段warehouse_name。 */
    @JsonProperty("warehouse_name") private final String warehouseName;
    /** 批号.生效日期；外部字段lot_effective_date。 */
    @JsonProperty("lot_effective_date") private final String lotEffectiveDate;
    /** 批号.有效截止日期；外部字段lot_expiration_date。 */
    @JsonProperty("lot_expiration_date") private final String lotExpirationDate;
    /** 批号；外部字段lot_no。 */
    @JsonProperty("lot_no") private final String lotNo;
    /** 批号.批号说明；外部字段lot_description。 */
    @JsonProperty("lot_description") private final String lotDescription;
    /** 参考单据.RTK；外部字段reference_source_type_key。 */
    @JsonProperty("reference_source_type_key") private final String referenceSourceTypeKey;
    /** 来源单据；外部字段source_doc_type。 */
    @JsonProperty("source_doc_type") private final String sourceDocType;
    /** 项目编号；外部字段project_no。 */
    @JsonProperty("project_no") private final String projectNo;
    /** 项目名称；外部字段project_name。 */
    @JsonProperty("project_name") private final String projectName;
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
    /** 税种编号；外部字段tax_no。 */
    @JsonProperty("tax_no") private final String taxNo;
    /** 税种.税种名称；外部字段tax_name。 */
    @JsonProperty("tax_name") private final String taxName;
    /** 参考单据单号；外部字段reference_doc_no。 */
    @JsonProperty("reference_doc_no") private final String referenceDocNo;
    /** 来源单号；外部字段source_doc_no。 */
    @JsonProperty("source_doc_no") private final String sourceDocNo;
    /** 来源序号；外部字段source_seq。 */
    @JsonProperty("source_seq") private final BigInteger sourceSeq;
    /** 来源次序号；外部字段source_sub_seq。 */
    @JsonProperty("source_sub_seq") private final BigInteger sourceSubSeq;
    /** 源订单号；外部字段source_order_doc_no。 */
    @JsonProperty("source_order_doc_no") private final String sourceOrderDocNo;
    /** 源订序号；外部字段source_order_seq。 */
    @JsonProperty("source_order_seq") private final BigInteger sourceOrderSeq;

    private PurchaseReturnReadResponseDataPurchaseReturnD(JsonNode node) {
        super(node);
        docNoSeq = exchangeInteger("doc_no_seq");
        itemDescription = text("item_description");
        itemSpec = text("item_spec");
        itemType = text("item_type");
        packingQty = text("packing_qty");
        numberOfPieces = numberText("number_of_pieces");
        inventoryQty = exchangeDecimal("inventory_qty");
        secondQty = exchangeDecimal("second_qty");
        valuationQty = exchangeDecimal("valuation_qty");
        price = exchangeDecimal("price");
        discountRate = exchangeDecimal("discount_rate");
        afterDiscountPrice = exchangeDecimal("after_discount_price");
        taxRate = exchangeDecimal("tax_rate");
        transCurrNotTaxAmount = exchangeDecimal("trans_curr_not_tax_amount");
        transCurrTax = exchangeDecimal("trans_curr_tax");
        localCurrNotTaxAmount = exchangeDecimal("local_curr_not_tax_amount");
        localCurrTax = exchangeDecimal("local_curr_tax");
        discountAmount = exchangeDecimal("discount_amount");
        amount = exchangeDecimal("amount");
        remark = text("remark");
        minusStockInQty = booleanText("minus_stock_in_qty");
        stockOutCloseCode = text("stock_out_close_code");
        stockOutBusinessQty = numberText("stock_out_business_qty");
        purchaseType = text("purchase_type");
        settlementLocalCurrNotTaxAmount = numberText("settlement_local_curr_not_tax_amount");
        settlementStatus = text("settlement_status");
        settlementLocalCurrTax = numberText("settlement_local_curr_tax");
        businessQty = exchangeDecimal("business_qty");
        settlementTransCurrNotTaxAmount = numberText("settlement_trans_curr_not_tax_amount");
        settlementTransCurrTax = numberText("settlement_trans_curr_tax");
        sourceDocTypeNo = text("source_doc_type_no");
        itemNo = text("item_no");
        itemFeatureNo = text("item_feature_no");
        itemFeatureSpec = text("item_feature_spec");
        drawingNo = text("drawing_no");
        businessUnitNo = text("business_unit_no");
        businessUnitName = text("business_unit_name");
        valuationUnitNo = text("valuation_unit_no");
        valuationUnitName = text("valuation_unit_name");
        invUnitNo = text("inv_unit_no");
        inventoryUnitName = text("inventory_unit_name");
        secondUnitNo = text("second_unit_no");
        secondUnitName = text("second_unit_name");
        packingMethod = text("packing_method");
        storageSpacesNo = text("storage_spaces_no");
        storageSpacesName = text("storage_spaces_name");
        warehouseNo = text("warehouse_no");
        warehouseName = text("warehouse_name");
        lotEffectiveDate = text("lot_effective_date");
        lotExpirationDate = text("lot_expiration_date");
        lotNo = text("lot_no");
        lotDescription = text("lot_description");
        referenceSourceTypeKey = text("reference_source_type_key");
        sourceDocType = text("source_doc_type");
        projectNo = text("project_no");
        projectName = text("project_name");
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
        taxNo = text("tax_no");
        taxName = text("tax_name");
        referenceDocNo = text("reference_doc_no");
        sourceDocNo = text("source_doc_no");
        sourceSeq = exchangeInteger("source_seq");
        sourceSubSeq = exchangeInteger("source_sub_seq");
        sourceOrderDocNo = text("source_order_doc_no");
        sourceOrderSeq = exchangeInteger("source_order_seq");
    }

    /** 从单个原始对象构造只读视图；不触发HTTP。 */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static PurchaseReturnReadResponseDataPurchaseReturnD from(JsonNode node) { return new PurchaseReturnReadResponseDataPurchaseReturnD(node); }

    /** 读取序号（doc_no_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getDocNoSeq() { return docNoSeq; }

    /** 读取品名（item_description）；缺失/null和未知字段可由getSource区分。 */
    public String getItemDescription() { return itemDescription; }

    /** 读取规格（item_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemSpec() { return itemSpec; }

    /** 读取商品类型（item_type）；缺失/null和未知字段可由getSource区分。 */
    public String getItemType() { return itemType; }

    /** 读取包装数量描述（packing_qty）；缺失/null和未知字段可由getSource区分。 */
    public String getPackingQty() { return packingQty; }

    /** 读取件数（number_of_pieces）；缺失/null和未知字段可由getSource区分。 */
    public String getNumberOfPieces() { return numberOfPieces; }

    /** 读取库存单位数量（inventory_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getInventoryQty() { return inventoryQty; }

    /** 读取第二数量（second_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSecondQty() { return secondQty; }

    /** 读取计价数量（valuation_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getValuationQty() { return valuationQty; }

    /** 读取单价（price）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getPrice() { return price; }

    /** 读取折扣率（discount_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getDiscountRate() { return discountRate; }

    /** 读取折扣后单价（after_discount_price）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAfterDiscountPrice() { return afterDiscountPrice; }

    /** 读取税率（tax_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTaxRate() { return taxRate; }

    /** 读取原币未税金额（trans_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTransCurrNotTaxAmount() { return transCurrNotTaxAmount; }

    /** 读取原币税额（trans_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getTransCurrTax() { return transCurrTax; }

    /** 读取本币未税金额（local_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getLocalCurrNotTaxAmount() { return localCurrNotTaxAmount; }

    /** 读取本币税额（local_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getLocalCurrTax() { return localCurrTax; }

    /** 读取折扣额（discount_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getDiscountAmount() { return discountAmount; }

    /** 读取金额（amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getAmount() { return amount; }

    /** 读取备注（remark）；缺失/null和未知字段可由getSource区分。 */
    public String getRemark() { return remark; }

    /** 读取扣已入库量（minus_stock_in_qty）；缺失/null和未知字段可由getSource区分。 */
    public String getMinusStockInQty() { return minusStockInQty; }

    /** 读取出库结束码（stock_out_close_code）；缺失/null和未知字段可由getSource区分。 */
    public String getStockOutCloseCode() { return stockOutCloseCode; }

    /** 读取已出库业务数量（stock_out_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public String getStockOutBusinessQty() { return stockOutBusinessQty; }

    /** 读取采购类型（purchase_type）；缺失/null和未知字段可由getSource区分。 */
    public String getPurchaseType() { return purchaseType; }

    /** 读取已结算本币未税金额（settlement_local_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementLocalCurrNotTaxAmount() { return settlementLocalCurrNotTaxAmount; }

    /** 读取结算状态（settlement_status）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementStatus() { return settlementStatus; }

    /** 读取已结算本币税额（settlement_local_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementLocalCurrTax() { return settlementLocalCurrTax; }

    /** 读取业务数量（business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getBusinessQty() { return businessQty; }

    /** 读取已结算原币未税金额（settlement_trans_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementTransCurrNotTaxAmount() { return settlementTransCurrNotTaxAmount; }

    /** 读取已结算原币税额（settlement_trans_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementTransCurrTax() { return settlementTransCurrTax; }

    /** 读取单据来源（source_doc_type_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocTypeNo() { return sourceDocTypeNo; }

    /** 读取品号（item_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemNo() { return itemNo; }

    /** 读取特征码编号（item_feature_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureNo() { return itemFeatureNo; }

    /** 读取特征码.规格（item_feature_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureSpec() { return itemFeatureSpec; }

    /** 读取品号.图号（drawing_no）；缺失/null和未知字段可由getSource区分。 */
    public String getDrawingNo() { return drawingNo; }

    /** 读取业务单位编号（business_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getBusinessUnitNo() { return businessUnitNo; }

    /** 读取业务单位.单位名称（business_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getBusinessUnitName() { return businessUnitName; }

    /** 读取计价单位.单位编号（valuation_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getValuationUnitNo() { return valuationUnitNo; }

    /** 读取计价单位.单位名称（valuation_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getValuationUnitName() { return valuationUnitName; }

    /** 读取品号.库存单位.单位编号（inv_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getInvUnitNo() { return invUnitNo; }

    /** 读取品号.库存单位.单位名称（inventory_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getInventoryUnitName() { return inventoryUnitName; }

    /** 读取品号.第二单位.单位编号（second_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSecondUnitNo() { return secondUnitNo; }

    /** 读取品号.第二单位.单位名称（second_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSecondUnitName() { return secondUnitName; }

    /** 读取包装方式.包装方式（packing_method）；缺失/null和未知字段可由getSource区分。 */
    public String getPackingMethod() { return packingMethod; }

    /** 读取库位编号（storage_spaces_no）；缺失/null和未知字段可由getSource区分。 */
    public String getStorageSpacesNo() { return storageSpacesNo; }

    /** 读取库位.库位说明（storage_spaces_name）；缺失/null和未知字段可由getSource区分。 */
    public String getStorageSpacesName() { return storageSpacesName; }

    /** 读取仓库编号（warehouse_no）；缺失/null和未知字段可由getSource区分。 */
    public String getWarehouseNo() { return warehouseNo; }

    /** 读取仓库.仓库名称（warehouse_name）；缺失/null和未知字段可由getSource区分。 */
    public String getWarehouseName() { return warehouseName; }

    /** 读取批号.生效日期（lot_effective_date）；缺失/null和未知字段可由getSource区分。 */
    public String getLotEffectiveDate() { return lotEffectiveDate; }

    /** 读取批号.有效截止日期（lot_expiration_date）；缺失/null和未知字段可由getSource区分。 */
    public String getLotExpirationDate() { return lotExpirationDate; }

    /** 读取批号（lot_no）；缺失/null和未知字段可由getSource区分。 */
    public String getLotNo() { return lotNo; }

    /** 读取批号.批号说明（lot_description）；缺失/null和未知字段可由getSource区分。 */
    public String getLotDescription() { return lotDescription; }

    /** 读取参考单据.RTK（reference_source_type_key）；缺失/null和未知字段可由getSource区分。 */
    public String getReferenceSourceTypeKey() { return referenceSourceTypeKey; }

    /** 读取来源单据（source_doc_type）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocType() { return sourceDocType; }

    /** 读取项目编号（project_no）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectNo() { return projectNo; }

    /** 读取项目名称（project_name）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectName() { return projectName; }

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

    /** 读取税种编号（tax_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxNo() { return taxNo; }

    /** 读取税种.税种名称（tax_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxName() { return taxName; }

    /** 读取参考单据单号（reference_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getReferenceDocNo() { return referenceDocNo; }

    /** 读取来源单号（source_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocNo() { return sourceDocNo; }

    /** 读取来源序号（source_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceSeq() { return sourceSeq; }

    /** 读取来源次序号（source_sub_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceSubSeq() { return sourceSubSeq; }

    /** 读取源订单号（source_order_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceOrderDocNo() { return sourceOrderDocNo; }

    /** 读取源订序号（source_order_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceOrderSeq() { return sourceOrderSeq; }

}
