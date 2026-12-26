package com.lixin.capability.digiwin.e10.response.im;

import com.fasterxml.jackson.annotation.*;
import com.lixin.capability.digiwin.e10.E10ManualMapping;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.BigInteger;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import java.util.List;

/** OAPI_IM_TRANSACTION_DOC Read_0001 response path=TRANSACTION_DOC_D；原始对象/未知字段始终保留，不推定必填。 */
// 保留已验证的 E10 数值或布尔响应及已有 String getter，详见 docs/digiwin-e10.md。
@E10ManualMapping("bd18479b21b44d1e5899dd2e6791767b9c9bbcd85b94bc1538a7ad73883997bc")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class TransactionDocReadResponseDataTransactionDocD extends E10ObservedRecord {
    /** 序号；外部字段seq。 */
    @JsonProperty("seq") private final BigInteger seq;
    /** 品号；外部字段item_no。 */
    @JsonProperty("item_no") private final String itemNo;
    /** 品名；外部字段item_name。 */
    @JsonProperty("item_name") private final String itemName;
    /** 规格；外部字段item_spec。 */
    @JsonProperty("item_spec") private final String itemSpec;
    /** 特征码；外部字段item_feature_no。 */
    @JsonProperty("item_feature_no") private final String itemFeatureNo;
    /** 特征码规格；外部字段item_feature_spec。 */
    @JsonProperty("item_feature_spec") private final String itemFeatureSpec;
    /** 仓库编号；外部字段warehouse_no。 */
    @JsonProperty("warehouse_no") private final String warehouseNo;
    /** 仓库名称；外部字段warehouse_name。 */
    @JsonProperty("warehouse_name") private final String warehouseName;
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
    /** 业务数量；外部字段business_qty。 */
    @JsonProperty("business_qty") private final BigDecimal businessQty;
    /** 业务单位编号；外部字段business_unit_no。 */
    @JsonProperty("business_unit_no") private final String businessUnitNo;
    /** 业务单位名称；外部字段business_unit_name。 */
    @JsonProperty("business_unit_name") private final String businessUnitName;
    /** 项目编号；外部字段project_no。 */
    @JsonProperty("project_no") private final String projectNo;
    /** 项目名称；外部字段project_name。 */
    @JsonProperty("project_name") private final String projectName;
    /** 库存单位数量；外部字段inventory_unit_qty。 */
    @JsonProperty("inventory_unit_qty") private final BigDecimal inventoryUnitQty;
    /** 第二数量；外部字段second_qty。 */
    @JsonProperty("second_qty") private final BigDecimal secondQty;
    /** 单位成本；外部字段unit_cost。 */
    @JsonProperty("unit_cost") private final BigDecimal unitCost;
    /** 成本金额；外部字段cost_amount。 */
    @JsonProperty("cost_amount") private final BigDecimal costAmount;
    /** 件数；外部字段number_of_pieces。 */
    @JsonProperty("number_of_pieces") private final BigInteger numberOfPieces;
    /** 备注；外部字段remark。 */
    @JsonProperty("remark") private final String remark;
    /** 序列号已采集量；外部字段sn_collect_qty。 */
    @JsonProperty("sn_collect_qty") private final String snCollectQty;
    /** 序列号检核码；外部字段sn_collect_status。 */
    @JsonProperty("sn_collect_status") private final String snCollectStatus;
    /** 来源单据；外部字段source_type_key。 */
    @JsonProperty("source_type_key") private final String sourceTypeKey;
    /** 来源单号；外部字段source_doc_no。 */
    @JsonProperty("source_doc_no") private final String sourceDocNo;
    /** 来源序号；外部字段source_doc_seq。 */
    @JsonProperty("source_doc_seq") private final BigInteger sourceDocSeq;
    /** 来源次序号；外部字段source_sub_doc_seq。 */
    @JsonProperty("source_sub_doc_seq") private final BigInteger sourceSubDocSeq;
    /** 工程码；外部字段engineering_code。 */
    @JsonProperty("engineering_code") private final String engineeringCode;
    /** 图号；外部字段graph_no。 */
    @JsonProperty("graph_no") private final String graphNo;
    /** 库存单位编号；外部字段inv_unit_no。 */
    @JsonProperty("inv_unit_no") private final String invUnitNo;
    /** 库存单位名称；外部字段inv_unit_name。 */
    @JsonProperty("inv_unit_name") private final String invUnitName;
    /** 第二单位编号；外部字段second_unit_no。 */
    @JsonProperty("second_unit_no") private final String secondUnitNo;
    /** 第二单位名称；外部字段second_unit_name。 */
    @JsonProperty("second_unit_name") private final String secondUnitName;
    /** 交易对象类型；外部字段trans_object_type。 */
    @JsonProperty("trans_object_type") private final String transObjectType;
    /** 交易对象编号；外部字段trans_object_no。 */
    @JsonProperty("trans_object_no") private final String transObjectNo;
    /** 交易对象名称；外部字段trans_object_name。 */
    @JsonProperty("trans_object_name") private final String transObjectName;
    /** 工厂/储运编号；外部字段plant_no。 */
    @JsonProperty("plant_no") private final String plantNo;
    /** 工厂/储运名称；外部字段plant_name。 */
    @JsonProperty("plant_name") private final String plantName;
    /** 成本调整类型；外部字段cost_adjust_type。 */
    @JsonProperty("cost_adjust_type") private final String costAdjustType;
    /** 需生成分录；外部字段post_gl_indicator。 */
    @JsonProperty("post_gl_indicator") private final String postGlIndicator;
    /** 参考源单；外部字段reference_source_type_key。 */
    @JsonProperty("reference_source_type_key") private final String referenceSourceTypeKey;
    /** 参考单号；外部字段reference_source_no。 */
    @JsonProperty("reference_source_no") private final String referenceSourceNo;
    /** 参考序号；外部字段reference_source_seq。 */
    @JsonProperty("reference_source_seq") private final BigInteger referenceSourceSeq;
    /** 转资源单；外部字段transfer_asset_source_type_key。 */
    @JsonProperty("transfer_asset_source_type_key") private final String transferAssetSourceTypeKey;
    /** 转资单号；外部字段transfer_asset_source_no。 */
    @JsonProperty("transfer_asset_source_no") private final String transferAssetSourceNo;
    /** 转资序号；外部字段transfer_asset_source_seq。 */
    @JsonProperty("transfer_asset_source_seq") private final BigInteger transferAssetSourceSeq;
    /** 转资状态；外部字段transfer_asset_status。 */
    @JsonProperty("transfer_asset_status") private final String transferAssetStatus;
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
    /** 库存交易单成本明细；外部字段stock_in_sd。 */
    @JsonProperty("stock_in_sd") private final List<TransactionDocReadResponseDataTransactionDocDTransactionDocSd> stockInSd;

    private TransactionDocReadResponseDataTransactionDocD(JsonNode node) {
        super(node);
        seq = exchangeInteger("seq");
        itemNo = text("item_no");
        itemName = text("item_name");
        itemSpec = text("item_spec");
        itemFeatureNo = text("item_feature_no");
        itemFeatureSpec = text("item_feature_spec");
        warehouseNo = text("warehouse_no");
        warehouseName = text("warehouse_name");
        storageSpacesNo = text("storage_spaces_no");
        storageSpacesName = text("storage_spaces_name");
        lotNo = text("lot_no");
        lotDescription = text("lot_description");
        effectiveDate = text("effective_date");
        effectiveDeadline = text("effective_deadline");
        businessQty = exchangeDecimal("business_qty");
        businessUnitNo = text("business_unit_no");
        businessUnitName = text("business_unit_name");
        projectNo = text("project_no");
        projectName = text("project_name");
        inventoryUnitQty = exchangeDecimal("inventory_unit_qty");
        secondQty = exchangeDecimal("second_qty");
        unitCost = exchangeDecimal("unit_cost");
        costAmount = exchangeDecimal("cost_amount");
        numberOfPieces = exchangeInteger("number_of_pieces");
        remark = text("remark");
        snCollectQty = numberText("sn_collect_qty");
        snCollectStatus = text("sn_collect_status");
        sourceTypeKey = text("source_type_key");
        sourceDocNo = text("source_doc_no");
        sourceDocSeq = exchangeInteger("source_doc_seq");
        sourceSubDocSeq = exchangeInteger("source_sub_doc_seq");
        engineeringCode = text("engineering_code");
        graphNo = text("graph_no");
        invUnitNo = text("inv_unit_no");
        invUnitName = text("inv_unit_name");
        secondUnitNo = text("second_unit_no");
        secondUnitName = text("second_unit_name");
        transObjectType = text("trans_object_type");
        transObjectNo = text("trans_object_no");
        transObjectName = text("trans_object_name");
        plantNo = text("plant_no");
        plantName = text("plant_name");
        costAdjustType = text("cost_adjust_type");
        postGlIndicator = booleanText("post_gl_indicator");
        referenceSourceTypeKey = text("reference_source_type_key");
        referenceSourceNo = text("reference_source_no");
        referenceSourceSeq = exchangeInteger("reference_source_seq");
        transferAssetSourceTypeKey = text("transfer_asset_source_type_key");
        transferAssetSourceNo = text("transfer_asset_source_no");
        transferAssetSourceSeq = exchangeInteger("transfer_asset_source_seq");
        transferAssetStatus = numberText("transfer_asset_status");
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
        stockInSd = records("stock_in_sd", TransactionDocReadResponseDataTransactionDocDTransactionDocSd::from);
    }

    /** 从单个原始对象构造只读视图；不触发HTTP。 */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static TransactionDocReadResponseDataTransactionDocD from(JsonNode node) { return new TransactionDocReadResponseDataTransactionDocD(node); }

    /** 读取序号（seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSeq() { return seq; }

    /** 读取品号（item_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemNo() { return itemNo; }

    /** 读取品名（item_name）；缺失/null和未知字段可由getSource区分。 */
    public String getItemName() { return itemName; }

    /** 读取规格（item_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemSpec() { return itemSpec; }

    /** 读取特征码（item_feature_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureNo() { return itemFeatureNo; }

    /** 读取特征码规格（item_feature_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureSpec() { return itemFeatureSpec; }

    /** 读取仓库编号（warehouse_no）；缺失/null和未知字段可由getSource区分。 */
    public String getWarehouseNo() { return warehouseNo; }

    /** 读取仓库名称（warehouse_name）；缺失/null和未知字段可由getSource区分。 */
    public String getWarehouseName() { return warehouseName; }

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

    /** 读取业务数量（business_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getBusinessQty() { return businessQty; }

    /** 读取业务单位编号（business_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getBusinessUnitNo() { return businessUnitNo; }

    /** 读取业务单位名称（business_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getBusinessUnitName() { return businessUnitName; }

    /** 读取项目编号（project_no）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectNo() { return projectNo; }

    /** 读取项目名称（project_name）；缺失/null和未知字段可由getSource区分。 */
    public String getProjectName() { return projectName; }

    /** 读取库存单位数量（inventory_unit_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getInventoryUnitQty() { return inventoryUnitQty; }

    /** 读取第二数量（second_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSecondQty() { return secondQty; }

    /** 读取单位成本（unit_cost）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getUnitCost() { return unitCost; }

    /** 读取成本金额（cost_amount）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getCostAmount() { return costAmount; }

    /** 读取件数（number_of_pieces）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getNumberOfPieces() { return numberOfPieces; }

    /** 读取备注（remark）；缺失/null和未知字段可由getSource区分。 */
    public String getRemark() { return remark; }

    /** 读取序列号已采集量（sn_collect_qty）；缺失/null和未知字段可由getSource区分。 */
    public String getSnCollectQty() { return snCollectQty; }

    /** 读取序列号检核码（sn_collect_status）；缺失/null和未知字段可由getSource区分。 */
    public String getSnCollectStatus() { return snCollectStatus; }

    /** 读取来源单据（source_type_key）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceTypeKey() { return sourceTypeKey; }

    /** 读取来源单号（source_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocNo() { return sourceDocNo; }

    /** 读取来源序号（source_doc_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceDocSeq() { return sourceDocSeq; }

    /** 读取来源次序号（source_sub_doc_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceSubDocSeq() { return sourceSubDocSeq; }

    /** 读取工程码（engineering_code）；缺失/null和未知字段可由getSource区分。 */
    public String getEngineeringCode() { return engineeringCode; }

    /** 读取图号（graph_no）；缺失/null和未知字段可由getSource区分。 */
    public String getGraphNo() { return graphNo; }

    /** 读取库存单位编号（inv_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getInvUnitNo() { return invUnitNo; }

    /** 读取库存单位名称（inv_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getInvUnitName() { return invUnitName; }

    /** 读取第二单位编号（second_unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSecondUnitNo() { return secondUnitNo; }

    /** 读取第二单位名称（second_unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSecondUnitName() { return secondUnitName; }

    /** 读取交易对象类型（trans_object_type）；缺失/null和未知字段可由getSource区分。 */
    public String getTransObjectType() { return transObjectType; }

    /** 读取交易对象编号（trans_object_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTransObjectNo() { return transObjectNo; }

    /** 读取交易对象名称（trans_object_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTransObjectName() { return transObjectName; }

    /** 读取工厂/储运编号（plant_no）；缺失/null和未知字段可由getSource区分。 */
    public String getPlantNo() { return plantNo; }

    /** 读取工厂/储运名称（plant_name）；缺失/null和未知字段可由getSource区分。 */
    public String getPlantName() { return plantName; }

    /** 读取成本调整类型（cost_adjust_type）；缺失/null和未知字段可由getSource区分。 */
    public String getCostAdjustType() { return costAdjustType; }

    /** 读取需生成分录（post_gl_indicator）；缺失/null和未知字段可由getSource区分。 */
    public String getPostGlIndicator() { return postGlIndicator; }

    /** 读取参考源单（reference_source_type_key）；缺失/null和未知字段可由getSource区分。 */
    public String getReferenceSourceTypeKey() { return referenceSourceTypeKey; }

    /** 读取参考单号（reference_source_no）；缺失/null和未知字段可由getSource区分。 */
    public String getReferenceSourceNo() { return referenceSourceNo; }

    /** 读取参考序号（reference_source_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getReferenceSourceSeq() { return referenceSourceSeq; }

    /** 读取转资源单（transfer_asset_source_type_key）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferAssetSourceTypeKey() { return transferAssetSourceTypeKey; }

    /** 读取转资单号（transfer_asset_source_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferAssetSourceNo() { return transferAssetSourceNo; }

    /** 读取转资序号（transfer_asset_source_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getTransferAssetSourceSeq() { return transferAssetSourceSeq; }

    /** 读取转资状态（transfer_asset_status）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferAssetStatus() { return transferAssetStatus; }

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

    /** 读取库存交易单成本明细（stock_in_sd）；缺失/null和未知字段可由getSource区分。 */
    public List<TransactionDocReadResponseDataTransactionDocDTransactionDocSd> getStockInSd() { return stockInSd; }

}
