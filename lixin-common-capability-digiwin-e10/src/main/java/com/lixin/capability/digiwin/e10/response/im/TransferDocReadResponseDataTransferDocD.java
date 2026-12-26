package com.lixin.capability.digiwin.e10.response.im;

import com.fasterxml.jackson.annotation.*;
import com.lixin.capability.digiwin.e10.E10ManualMapping;
import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.math.BigInteger;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;

/** OAPI_IM_TRANSFER_DOC Read_0001 response path=TRANSFER_DOC_D；原始对象/未知字段始终保留，不推定必填。 */
// 保留已验证的 E10 数值或布尔响应及已有 String getter，详见 docs/digiwin-e10.md。
@E10ManualMapping("d4f7106755d350b42b9cee8ef39863889f7e3f8decd67464300ebde867e8fce5")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class TransferDocReadResponseDataTransferDocD extends E10ObservedRecord {
    /** 序号；外部字段seq。 */
    @JsonProperty("seq") private final BigInteger seq;
    /** 品号；外部字段item_no。 */
    @JsonProperty("item_no") private final String itemNo;
    /** 品名；外部字段item_name。 */
    @JsonProperty("item_name") private final String itemName;
    /** 品号描述；外部字段item_description。 */
    @JsonProperty("item_description") private final String itemDescription;
    /** 品号规格；外部字段item_spec。 */
    @JsonProperty("item_spec") private final String itemSpec;
    /** 特征码；外部字段item_feature_no。 */
    @JsonProperty("item_feature_no") private final String itemFeatureNo;
    /** 规格；外部字段feature_no_spec。 */
    @JsonProperty("feature_no_spec") private final String featureNoSpec;
    /** 来源单据；外部字段source_doc_type。 */
    @JsonProperty("source_doc_type") private final String sourceDocType;
    /** 来源单号；外部字段source_doc_no。 */
    @JsonProperty("source_doc_no") private final String sourceDocNo;
    /** 来源序号；外部字段source_doc_seq。 */
    @JsonProperty("source_doc_seq") private final BigInteger sourceDocSeq;
    /** 来源子序号；外部字段source_sub_seq。 */
    @JsonProperty("source_sub_seq") private final BigInteger sourceSubSeq;
    /** 转出仓库编号；外部字段transfer_out_warehouse_no。 */
    @JsonProperty("transfer_out_warehouse_no") private final String transferOutWarehouseNo;
    /** 转出仓库名称；外部字段transfer_out_warehouse_name。 */
    @JsonProperty("transfer_out_warehouse_name") private final String transferOutWarehouseName;
    /** 转出库位编号；外部字段transfer_out_warehouse_storage_spaces_no。 */
    @JsonProperty("transfer_out_warehouse_storage_spaces_no") private final String transferOutWarehouseStorageSpacesNo;
    /** 转出库位名称；外部字段transfer_out_warehouse_storage_spaces_name。 */
    @JsonProperty("transfer_out_warehouse_storage_spaces_name") private final String transferOutWarehouseStorageSpacesName;
    /** 转入仓库编号；外部字段transfer_in_warehouse_no。 */
    @JsonProperty("transfer_in_warehouse_no") private final String transferInWarehouseNo;
    /** 转入仓库名称；外部字段transfer_in_warehouse_name。 */
    @JsonProperty("transfer_in_warehouse_name") private final String transferInWarehouseName;
    /** 转入库位编号；外部字段transfer_in_warehouse_storage_spaces_no。 */
    @JsonProperty("transfer_in_warehouse_storage_spaces_no") private final String transferInWarehouseStorageSpacesNo;
    /** 转入库位说明；外部字段transfer_in_warehouse_storage_spaces_name。 */
    @JsonProperty("transfer_in_warehouse_storage_spaces_name") private final String transferInWarehouseStorageSpacesName;
    /** 批号；外部字段lot_no。 */
    @JsonProperty("lot_no") private final String lotNo;
    /** 批号说明；外部字段lot_description。 */
    @JsonProperty("lot_description") private final String lotDescription;
    /** 生效日期；外部字段effective_date。 */
    @JsonProperty("effective_date") private final String effectiveDate;
    /** 失效日期；外部字段expiration_date。 */
    @JsonProperty("expiration_date") private final String expirationDate;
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
    /** 单位编号；外部字段unit_no。 */
    @JsonProperty("unit_no") private final String unitNo;
    /** 单位名称；外部字段unit_name。 */
    @JsonProperty("unit_name") private final String unitName;
    /** 第二数量；外部字段second_qty。 */
    @JsonProperty("second_qty") private final BigDecimal secondQty;
    /** 件数；外部字段number_of_pieces。 */
    @JsonProperty("number_of_pieces") private final BigInteger numberOfPieces;
    /** 备注；外部字段remark。 */
    @JsonProperty("remark") private final String remark;
    /** 序列号已采集数量；外部字段sn_collect_qty。 */
    @JsonProperty("sn_collect_qty") private final String snCollectQty;
    /** 序列号收集状态；外部字段sn_collect_status。 */
    @JsonProperty("sn_collect_status") private final String snCollectStatus;
    /** 自定义字段0；外部字段udf001。 */
    @JsonProperty("udf001") private final String udf001;
    /** 自定义字段1；外部字段udf002。 */
    @JsonProperty("udf002") private final String udf002;
    /** 自定义字段2；外部字段udf003。 */
    @JsonProperty("udf003") private final String udf003;
    /** 自定义字段3；外部字段udf011。 */
    @JsonProperty("udf011") private final String udf011;
    /** 自定义字段4；外部字段udf012。 */
    @JsonProperty("udf012") private final String udf012;
    /** 自定义字段5；外部字段udf013。 */
    @JsonProperty("udf013") private final String udf013;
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
    /** 已调拨业务数量；外部字段transfer_business_qty。 */
    @JsonProperty("transfer_business_qty") private final String transferBusinessQty;
    /** 结束状态；外部字段close_status。 */
    @JsonProperty("close_status") private final String closeStatus;
    /** 检核状态；外部字段check_status。 */
    @JsonProperty("check_status") private final String checkStatus;

    private TransferDocReadResponseDataTransferDocD(JsonNode node) {
        super(node);
        seq = exchangeInteger("seq");
        itemNo = text("item_no");
        itemName = text("item_name");
        itemDescription = text("item_description");
        itemSpec = text("item_spec");
        itemFeatureNo = text("item_feature_no");
        featureNoSpec = text("feature_no_spec");
        sourceDocType = text("source_doc_type");
        sourceDocNo = text("source_doc_no");
        sourceDocSeq = exchangeInteger("source_doc_seq");
        sourceSubSeq = exchangeInteger("source_sub_seq");
        transferOutWarehouseNo = text("transfer_out_warehouse_no");
        transferOutWarehouseName = text("transfer_out_warehouse_name");
        transferOutWarehouseStorageSpacesNo = text("transfer_out_warehouse_storage_spaces_no");
        transferOutWarehouseStorageSpacesName = text("transfer_out_warehouse_storage_spaces_name");
        transferInWarehouseNo = text("transfer_in_warehouse_no");
        transferInWarehouseName = text("transfer_in_warehouse_name");
        transferInWarehouseStorageSpacesNo = text("transfer_in_warehouse_storage_spaces_no");
        transferInWarehouseStorageSpacesName = text("transfer_in_warehouse_storage_spaces_name");
        lotNo = text("lot_no");
        lotDescription = text("lot_description");
        effectiveDate = text("effective_date");
        expirationDate = text("expiration_date");
        businessQty = exchangeDecimal("business_qty");
        businessUnitNo = text("business_unit_no");
        businessUnitName = text("business_unit_name");
        projectNo = text("project_no");
        projectName = text("project_name");
        inventoryUnitQty = exchangeDecimal("inventory_unit_qty");
        unitNo = text("unit_no");
        unitName = text("unit_name");
        secondQty = exchangeDecimal("second_qty");
        numberOfPieces = exchangeInteger("number_of_pieces");
        remark = text("remark");
        snCollectQty = numberText("sn_collect_qty");
        snCollectStatus = text("sn_collect_status");
        udf001 = numberText("udf001");
        udf002 = numberText("udf002");
        udf003 = numberText("udf003");
        udf011 = numberText("udf011");
        udf012 = numberText("udf012");
        udf013 = numberText("udf013");
        udf021 = text("udf021");
        udf022 = text("udf022");
        udf023 = text("udf023");
        udf024 = text("udf024");
        udf025 = text("udf025");
        udf026 = text("udf026");
        udf041 = text("udf041");
        udf042 = text("udf042");
        transferBusinessQty = numberText("transfer_business_qty");
        closeStatus = text("close_status");
        checkStatus = text("check_status");
    }

    /** 从单个原始对象构造只读视图；不触发HTTP。 */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static TransferDocReadResponseDataTransferDocD from(JsonNode node) { return new TransferDocReadResponseDataTransferDocD(node); }

    /** 读取序号（seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSeq() { return seq; }

    /** 读取品号（item_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemNo() { return itemNo; }

    /** 读取品名（item_name）；缺失/null和未知字段可由getSource区分。 */
    public String getItemName() { return itemName; }

    /** 读取品号描述（item_description）；缺失/null和未知字段可由getSource区分。 */
    public String getItemDescription() { return itemDescription; }

    /** 读取品号规格（item_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getItemSpec() { return itemSpec; }

    /** 读取特征码（item_feature_no）；缺失/null和未知字段可由getSource区分。 */
    public String getItemFeatureNo() { return itemFeatureNo; }

    /** 读取规格（feature_no_spec）；缺失/null和未知字段可由getSource区分。 */
    public String getFeatureNoSpec() { return featureNoSpec; }

    /** 读取来源单据（source_doc_type）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocType() { return sourceDocType; }

    /** 读取来源单号（source_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceDocNo() { return sourceDocNo; }

    /** 读取来源序号（source_doc_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceDocSeq() { return sourceDocSeq; }

    /** 读取来源子序号（source_sub_seq）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getSourceSubSeq() { return sourceSubSeq; }

    /** 读取转出仓库编号（transfer_out_warehouse_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferOutWarehouseNo() { return transferOutWarehouseNo; }

    /** 读取转出仓库名称（transfer_out_warehouse_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferOutWarehouseName() { return transferOutWarehouseName; }

    /** 读取转出库位编号（transfer_out_warehouse_storage_spaces_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferOutWarehouseStorageSpacesNo() { return transferOutWarehouseStorageSpacesNo; }

    /** 读取转出库位名称（transfer_out_warehouse_storage_spaces_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferOutWarehouseStorageSpacesName() { return transferOutWarehouseStorageSpacesName; }

    /** 读取转入仓库编号（transfer_in_warehouse_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferInWarehouseNo() { return transferInWarehouseNo; }

    /** 读取转入仓库名称（transfer_in_warehouse_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferInWarehouseName() { return transferInWarehouseName; }

    /** 读取转入库位编号（transfer_in_warehouse_storage_spaces_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferInWarehouseStorageSpacesNo() { return transferInWarehouseStorageSpacesNo; }

    /** 读取转入库位说明（transfer_in_warehouse_storage_spaces_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferInWarehouseStorageSpacesName() { return transferInWarehouseStorageSpacesName; }

    /** 读取批号（lot_no）；缺失/null和未知字段可由getSource区分。 */
    public String getLotNo() { return lotNo; }

    /** 读取批号说明（lot_description）；缺失/null和未知字段可由getSource区分。 */
    public String getLotDescription() { return lotDescription; }

    /** 读取生效日期（effective_date）；缺失/null和未知字段可由getSource区分。 */
    public String getEffectiveDate() { return effectiveDate; }

    /** 读取失效日期（expiration_date）；缺失/null和未知字段可由getSource区分。 */
    public String getExpirationDate() { return expirationDate; }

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

    /** 读取单位编号（unit_no）；缺失/null和未知字段可由getSource区分。 */
    public String getUnitNo() { return unitNo; }

    /** 读取单位名称（unit_name）；缺失/null和未知字段可由getSource区分。 */
    public String getUnitName() { return unitName; }

    /** 读取第二数量（second_qty）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getSecondQty() { return secondQty; }

    /** 读取件数（number_of_pieces）；缺失/null和未知字段可由getSource区分。 */
    public BigInteger getNumberOfPieces() { return numberOfPieces; }

    /** 读取备注（remark）；缺失/null和未知字段可由getSource区分。 */
    public String getRemark() { return remark; }

    /** 读取序列号已采集数量（sn_collect_qty）；缺失/null和未知字段可由getSource区分。 */
    public String getSnCollectQty() { return snCollectQty; }

    /** 读取序列号收集状态（sn_collect_status）；缺失/null和未知字段可由getSource区分。 */
    public String getSnCollectStatus() { return snCollectStatus; }

    /** 读取自定义字段0（udf001）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf001() { return udf001; }

    /** 读取自定义字段1（udf002）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf002() { return udf002; }

    /** 读取自定义字段2（udf003）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf003() { return udf003; }

    /** 读取自定义字段3（udf011）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf011() { return udf011; }

    /** 读取自定义字段4（udf012）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf012() { return udf012; }

    /** 读取自定义字段5（udf013）；缺失/null和未知字段可由getSource区分。 */
    public String getUdf013() { return udf013; }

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

    /** 读取已调拨业务数量（transfer_business_qty）；缺失/null和未知字段可由getSource区分。 */
    public String getTransferBusinessQty() { return transferBusinessQty; }

    /** 读取结束状态（close_status）；缺失/null和未知字段可由getSource区分。 */
    public String getCloseStatus() { return closeStatus; }

    /** 读取检核状态（check_status）；缺失/null和未知字段可由getSource区分。 */
    public String getCheckStatus() { return checkStatus; }

}
