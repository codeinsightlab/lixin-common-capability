package com.lixin.capability.digiwin.e10.response.po;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10ManualMapping;
import java.math.BigDecimal;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import java.util.List;

/** OAPI_PO_PURCHASE_RETURN Read_0001 response path=根；原始对象/未知字段始终保留，不推定必填。 */
// 件数、原币和本币未税金额及税额、单据顺序允许 JSON 数字和文本，保留 String getter 和原始节点。
@E10ManualMapping("79381bbbf622f9b266b71fe417b937a7324c18db0974ae81ab7ec55ad65a88dc")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class PurchaseReturnReadResponseData extends E10ObservedRecord {
    /** 单号；外部字段doc_no。 */
    @JsonProperty("doc_no") private final String docNo;
    /** 单据日期；外部字段doc_date。 */
    @JsonProperty("doc_date") private final String docDate;
    /** 退货日期；外部字段return_date。 */
    @JsonProperty("return_date") private final String returnDate;
    /** 联系人；外部字段supplier_contact_person。 */
    @JsonProperty("supplier_contact_person") private final String supplierContactPerson;
    /** 地址；外部字段supplier_address。 */
    @JsonProperty("supplier_address") private final String supplierAddress;
    /** 汇率；外部字段exchange_rate。 */
    @JsonProperty("exchange_rate") private final BigDecimal exchangeRate;
    /** 含税；外部字段tax_included。 */
    @JsonProperty("tax_included") private final Boolean taxIncluded;
    /** 结算联系人；外部字段settlement_contact_person。 */
    @JsonProperty("settlement_contact_person") private final String settlementContactPerson;
    /** 结算地址；外部字段settlement_address。 */
    @JsonProperty("settlement_address") private final String settlementAddress;
    /** 退货方式；外部字段return_mode。 */
    @JsonProperty("return_mode") private final String returnMode;
    /** 退货说明；外部字段return_reason。 */
    @JsonProperty("return_reason") private final String returnReason;
    /** 件数；外部字段number_of_pieces。 */
    @JsonProperty("number_of_pieces") private final String numberOfPieces;
    /** 原币未税金额；外部字段trans_curr_not_tax_amount。 */
    @JsonProperty("trans_curr_not_tax_amount") private final String transCurrNotTaxAmount;
    /** 本币未税金额；外部字段local_curr_not_tax_amount。 */
    @JsonProperty("local_curr_not_tax_amount") private final String localCurrNotTaxAmount;
    /** 原币税额；外部字段trans_curr_tax。 */
    @JsonProperty("trans_curr_tax") private final String transCurrTax;
    /** 本币税额；外部字段local_curr_tax。 */
    @JsonProperty("local_curr_tax") private final String localCurrTax;
    /** 备注；外部字段remark。 */
    @JsonProperty("remark") private final String remark;
    /** 供应商全称；外部字段supplier_name。 */
    @JsonProperty("supplier_name") private final String supplierName;
    /** 可抵扣VAT标识；外部字段deductible_value_added_tax_flag。 */
    @JsonProperty("deductible_value_added_tax_flag") private final Boolean deductibleValueAddedTaxFlag;
    /** 直接结账；外部字段direct_settlement。 */
    @JsonProperty("direct_settlement") private final Boolean directSettlement;
    /** 出库状态；外部字段stock_out_status。 */
    @JsonProperty("stock_out_status") private final String stockOutStatus;
    /** 当前可结算；外部字段can_current_settlement。 */
    @JsonProperty("can_current_settlement") private final Boolean canCurrentSettlement;
    /** 随货附票；外部字段attached_invoice_with_goods。 */
    @JsonProperty("attached_invoice_with_goods") private final Boolean attachedInvoiceWithGoods;
    /** 税务发票号码；外部字段tax_invoice_no。 */
    @JsonProperty("tax_invoice_no") private final String taxInvoiceNo;
    /** 整单协同；外部字段whole_teamwork。 */
    @JsonProperty("whole_teamwork") private final Boolean wholeTeamwork;
    /** 抛转单号；外部字段generate_doc_no。 */
    @JsonProperty("generate_doc_no") private final String generateDocNo;
    /** 抛转状态；外部字段throw_status。 */
    @JsonProperty("throw_status") private final Boolean throwStatus;
    /** 单据顺序；外部字段doc_order。 */
    @JsonProperty("doc_order") private final String docOrder;
    /** 营运域编号；外部字段om_region_id。 */
    @JsonProperty("om_region_id") private final String omRegionId;
    /** 组织类型.采购域信息.采购域名称；外部字段supply_center_name。 */
    @JsonProperty("supply_center_name") private final String supplyCenterName;
    /** 供应商编号；外部字段supplier_no。 */
    @JsonProperty("supplier_no") private final String supplierNo;
    /** 供应商.供应商简称；外部字段supplier_shortname。 */
    @JsonProperty("supplier_shortname") private final String supplierShortname;
    /** 单据状态属性；外部字段approve_status。 */
    @JsonProperty("approve_status") private final String approveStatus;
    /** 结算公司.简称；外部字段settlement_company_name。 */
    @JsonProperty("settlement_company_name") private final String settlementCompanyName;
    /** 币别编号；外部字段currency_no。 */
    @JsonProperty("currency_no") private final String currencyNo;
    /** 币种.货币名称；外部字段currency_name。 */
    @JsonProperty("currency_name") private final String currencyName;
    /** 付款条件.名称；外部字段payment_condition。 */
    @JsonProperty("payment_condition") private final String paymentCondition;
    /** 运输方式.运输方式描述；外部字段transport_mode_description。 */
    @JsonProperty("transport_mode_description") private final String transportModeDescription;
    /** 协同关系.协同关系名称；外部字段supply_teamwork_name。 */
    @JsonProperty("supply_teamwork_name") private final String supplyTeamworkName;
    /** 结算供应商编号；外部字段settlement_supplier_no。 */
    @JsonProperty("settlement_supplier_no") private final String settlementSupplierNo;
    /** 结算供应商.供应商简称；外部字段settlement_supplier_name。 */
    @JsonProperty("settlement_supplier_name") private final String settlementSupplierName;
    /** 发票种类.税务发票种类名称；外部字段tax_invoice_category_name。 */
    @JsonProperty("tax_invoice_category_name") private final String taxInvoiceCategoryName;
    /** 单据性质；外部字段doc_property。 */
    @JsonProperty("doc_property") private final String docProperty;
    /** 最终供应商.供应商编号；外部字段final_supplier_no。 */
    @JsonProperty("final_supplier_no") private final String finalSupplierNo;
    /** 最终供应商.供应商简称；外部字段final_supplier_name。 */
    @JsonProperty("final_supplier_name") private final String finalSupplierName;
    /** 协同关系.供应协同关系信息.协同关系编号；外部字段teamwork_no。 */
    @JsonProperty("teamwork_no") private final String teamworkNo;
    /** 协同关系.供应协同关系信息.协同关系名称；外部字段teamwork_name。 */
    @JsonProperty("teamwork_name") private final String teamworkName;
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
    /** 单据类型.单据名称；外部字段doc_type_name。 */
    @JsonProperty("doc_type_name") private final String docTypeName;
    /** 营运据点编号；外部字段om_site_id。 */
    @JsonProperty("om_site_id") private final String omSiteId;
    /** 工厂/储运.工厂/储运名称；外部字段plant_name。 */
    @JsonProperty("plant_name") private final String plantName;
    /** 单据类型编号；外部字段doc_type_no。 */
    @JsonProperty("doc_type_no") private final String docTypeNo;
    /** 组织类型.RTK；外部字段source_type_key。 */
    @JsonProperty("source_type_key") private final String sourceTypeKey;
    /** 修改人.登录名；外部字段approver_no。 */
    @JsonProperty("approver_no") private final String approverNo;
    /** 修改人.用户名；外部字段approver_name。 */
    @JsonProperty("approver_name") private final String approverName;
    /** 修改日期；外部字段approve_date。 */
    @JsonProperty("approve_date") private final String approveDate;
    /** 创建者.登录名；外部字段create_user_no。 */
    @JsonProperty("create_user_no") private final String createUserNo;
    /** 创建者.用户名；外部字段create_user_name。 */
    @JsonProperty("create_user_name") private final String createUserName;
    /** 创建日期；外部字段create_date。 */
    @JsonProperty("create_date") private final String createDate;
    /** 最后修改者.登录名；外部字段last_modify_user_no。 */
    @JsonProperty("last_modify_user_no") private final String lastModifyUserNo;
    /** 最后修改者.用户名；外部字段last_modify_user_name。 */
    @JsonProperty("last_modify_user_name") private final String lastModifyUserName;
    /** 最后修改日期；外部字段last_modify_date。 */
    @JsonProperty("last_modify_date") private final String lastModifyDate;
    /** 修改者.登录名；外部字段modify_user_no。 */
    @JsonProperty("modify_user_no") private final String modifyUserNo;
    /** 修改者.用户名；外部字段modify_user_name。 */
    @JsonProperty("modify_user_name") private final String modifyUserName;
    /** 修改日期；外部字段modify_date。 */
    @JsonProperty("modify_date") private final String modifyDate;
    /** 采购退货单单身；外部字段purchase_return_detail。 */
    @JsonProperty("purchase_return_detail") private final List<PurchaseReturnReadResponseDataPurchaseReturnD> purchaseReturnDetail;

    private PurchaseReturnReadResponseData(JsonNode node) {
        super(node);
        docNo = text("doc_no");
        docDate = text("doc_date");
        returnDate = text("return_date");
        supplierContactPerson = text("supplier_contact_person");
        supplierAddress = text("supplier_address");
        exchangeRate = exchangeDecimal("exchange_rate");
        taxIncluded = exchangeBool("tax_included");
        settlementContactPerson = text("settlement_contact_person");
        settlementAddress = text("settlement_address");
        returnMode = text("return_mode");
        returnReason = text("return_reason");
        numberOfPieces = numberText("number_of_pieces");
        transCurrNotTaxAmount = numberText("trans_curr_not_tax_amount");
        localCurrNotTaxAmount = numberText("local_curr_not_tax_amount");
        transCurrTax = numberText("trans_curr_tax");
        localCurrTax = numberText("local_curr_tax");
        remark = text("remark");
        supplierName = text("supplier_name");
        deductibleValueAddedTaxFlag = exchangeBool("deductible_value_added_tax_flag");
        directSettlement = exchangeBool("direct_settlement");
        stockOutStatus = text("stock_out_status");
        canCurrentSettlement = exchangeBool("can_current_settlement");
        attachedInvoiceWithGoods = exchangeBool("attached_invoice_with_goods");
        taxInvoiceNo = text("tax_invoice_no");
        wholeTeamwork = exchangeBool("whole_teamwork");
        generateDocNo = text("generate_doc_no");
        throwStatus = exchangeBool("throw_status");
        docOrder = numberText("doc_order");
        omRegionId = text("om_region_id");
        supplyCenterName = text("supply_center_name");
        supplierNo = text("supplier_no");
        supplierShortname = text("supplier_shortname");
        approveStatus = text("approve_status");
        settlementCompanyName = text("settlement_company_name");
        currencyNo = text("currency_no");
        currencyName = text("currency_name");
        paymentCondition = text("payment_condition");
        transportModeDescription = text("transport_mode_description");
        supplyTeamworkName = text("supply_teamwork_name");
        settlementSupplierNo = text("settlement_supplier_no");
        settlementSupplierName = text("settlement_supplier_name");
        taxInvoiceCategoryName = text("tax_invoice_category_name");
        docProperty = text("doc_property");
        finalSupplierNo = text("final_supplier_no");
        finalSupplierName = text("final_supplier_name");
        teamworkNo = text("teamwork_no");
        teamworkName = text("teamwork_name");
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
        docTypeName = text("doc_type_name");
        omSiteId = text("om_site_id");
        plantName = text("plant_name");
        docTypeNo = text("doc_type_no");
        sourceTypeKey = text("source_type_key");
        approverNo = text("approver_no");
        approverName = text("approver_name");
        approveDate = text("approve_date");
        createUserNo = text("create_user_no");
        createUserName = text("create_user_name");
        createDate = text("create_date");
        lastModifyUserNo = text("last_modify_user_no");
        lastModifyUserName = text("last_modify_user_name");
        lastModifyDate = text("last_modify_date");
        modifyUserNo = text("modify_user_no");
        modifyUserName = text("modify_user_name");
        modifyDate = text("modify_date");
        purchaseReturnDetail = records("purchase_return_detail", PurchaseReturnReadResponseDataPurchaseReturnD::from);
    }

    /** 从单个原始对象构造只读视图；不触发HTTP。 */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static PurchaseReturnReadResponseData from(JsonNode node) { return new PurchaseReturnReadResponseData(node); }

    /** 读取单号（doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getDocNo() { return docNo; }

    /** 读取单据日期（doc_date）；缺失/null和未知字段可由getSource区分。 */
    public String getDocDate() { return docDate; }

    /** 读取退货日期（return_date）；缺失/null和未知字段可由getSource区分。 */
    public String getReturnDate() { return returnDate; }

    /** 读取联系人（supplier_contact_person）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierContactPerson() { return supplierContactPerson; }

    /** 读取地址（supplier_address）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierAddress() { return supplierAddress; }

    /** 读取汇率（exchange_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getExchangeRate() { return exchangeRate; }

    /** 读取含税（tax_included）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getTaxIncluded() { return taxIncluded; }

    /** 读取结算联系人（settlement_contact_person）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementContactPerson() { return settlementContactPerson; }

    /** 读取结算地址（settlement_address）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementAddress() { return settlementAddress; }

    /** 读取退货方式（return_mode）；缺失/null和未知字段可由getSource区分。 */
    public String getReturnMode() { return returnMode; }

    /** 读取退货说明（return_reason）；缺失/null和未知字段可由getSource区分。 */
    public String getReturnReason() { return returnReason; }

    /** 读取件数（number_of_pieces）；缺失/null和未知字段可由getSource区分。 */
    public String getNumberOfPieces() { return numberOfPieces; }

    /** 读取原币未税金额（trans_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public String getTransCurrNotTaxAmount() { return transCurrNotTaxAmount; }

    /** 读取本币未税金额（local_curr_not_tax_amount）；缺失/null和未知字段可由getSource区分。 */
    public String getLocalCurrNotTaxAmount() { return localCurrNotTaxAmount; }

    /** 读取原币税额（trans_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public String getTransCurrTax() { return transCurrTax; }

    /** 读取本币税额（local_curr_tax）；缺失/null和未知字段可由getSource区分。 */
    public String getLocalCurrTax() { return localCurrTax; }

    /** 读取备注（remark）；缺失/null和未知字段可由getSource区分。 */
    public String getRemark() { return remark; }

    /** 读取供应商全称（supplier_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierName() { return supplierName; }

    /** 读取可抵扣VAT标识（deductible_value_added_tax_flag）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getDeductibleValueAddedTaxFlag() { return deductibleValueAddedTaxFlag; }

    /** 读取直接结账（direct_settlement）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getDirectSettlement() { return directSettlement; }

    /** 读取出库状态（stock_out_status）；缺失/null和未知字段可由getSource区分。 */
    public String getStockOutStatus() { return stockOutStatus; }

    /** 读取当前可结算（can_current_settlement）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getCanCurrentSettlement() { return canCurrentSettlement; }

    /** 读取随货附票（attached_invoice_with_goods）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getAttachedInvoiceWithGoods() { return attachedInvoiceWithGoods; }

    /** 读取税务发票号码（tax_invoice_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxInvoiceNo() { return taxInvoiceNo; }

    /** 读取整单协同（whole_teamwork）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getWholeTeamwork() { return wholeTeamwork; }

    /** 读取抛转单号（generate_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getGenerateDocNo() { return generateDocNo; }

    /** 读取抛转状态（throw_status）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getThrowStatus() { return throwStatus; }

    /** 读取单据顺序（doc_order）；缺失/null和未知字段可由getSource区分。 */
    public String getDocOrder() { return docOrder; }

    /** 读取营运域编号（om_region_id）；缺失/null和未知字段可由getSource区分。 */
    public String getOmRegionId() { return omRegionId; }

    /** 读取组织类型.采购域信息.采购域名称（supply_center_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplyCenterName() { return supplyCenterName; }

    /** 读取供应商编号（supplier_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierNo() { return supplierNo; }

    /** 读取供应商.供应商简称（supplier_shortname）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierShortname() { return supplierShortname; }

    /** 读取单据状态属性（approve_status）；缺失/null和未知字段可由getSource区分。 */
    public String getApproveStatus() { return approveStatus; }

    /** 读取结算公司.简称（settlement_company_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementCompanyName() { return settlementCompanyName; }

    /** 读取币别编号（currency_no）；缺失/null和未知字段可由getSource区分。 */
    public String getCurrencyNo() { return currencyNo; }

    /** 读取币种.货币名称（currency_name）；缺失/null和未知字段可由getSource区分。 */
    public String getCurrencyName() { return currencyName; }

    /** 读取付款条件.名称（payment_condition）；缺失/null和未知字段可由getSource区分。 */
    public String getPaymentCondition() { return paymentCondition; }

    /** 读取运输方式.运输方式描述（transport_mode_description）；缺失/null和未知字段可由getSource区分。 */
    public String getTransportModeDescription() { return transportModeDescription; }

    /** 读取协同关系.协同关系名称（supply_teamwork_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplyTeamworkName() { return supplyTeamworkName; }

    /** 读取结算供应商编号（settlement_supplier_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementSupplierNo() { return settlementSupplierNo; }

    /** 读取结算供应商.供应商简称（settlement_supplier_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementSupplierName() { return settlementSupplierName; }

    /** 读取发票种类.税务发票种类名称（tax_invoice_category_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxInvoiceCategoryName() { return taxInvoiceCategoryName; }

    /** 读取单据性质（doc_property）；缺失/null和未知字段可由getSource区分。 */
    public String getDocProperty() { return docProperty; }

    /** 读取最终供应商.供应商编号（final_supplier_no）；缺失/null和未知字段可由getSource区分。 */
    public String getFinalSupplierNo() { return finalSupplierNo; }

    /** 读取最终供应商.供应商简称（final_supplier_name）；缺失/null和未知字段可由getSource区分。 */
    public String getFinalSupplierName() { return finalSupplierName; }

    /** 读取协同关系.供应协同关系信息.协同关系编号（teamwork_no）；缺失/null和未知字段可由getSource区分。 */
    public String getTeamworkNo() { return teamworkNo; }

    /** 读取协同关系.供应协同关系信息.协同关系名称（teamwork_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTeamworkName() { return teamworkName; }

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

    /** 读取单据类型.单据名称（doc_type_name）；缺失/null和未知字段可由getSource区分。 */
    public String getDocTypeName() { return docTypeName; }

    /** 读取营运据点编号（om_site_id）；缺失/null和未知字段可由getSource区分。 */
    public String getOmSiteId() { return omSiteId; }

    /** 读取工厂/储运.工厂/储运名称（plant_name）；缺失/null和未知字段可由getSource区分。 */
    public String getPlantName() { return plantName; }

    /** 读取单据类型编号（doc_type_no）；缺失/null和未知字段可由getSource区分。 */
    public String getDocTypeNo() { return docTypeNo; }

    /** 读取组织类型.RTK（source_type_key）；缺失/null和未知字段可由getSource区分。 */
    public String getSourceTypeKey() { return sourceTypeKey; }

    /** 读取修改人.登录名（approver_no）；缺失/null和未知字段可由getSource区分。 */
    public String getApproverNo() { return approverNo; }

    /** 读取修改人.用户名（approver_name）；缺失/null和未知字段可由getSource区分。 */
    public String getApproverName() { return approverName; }

    /** 读取修改日期（approve_date）；缺失/null和未知字段可由getSource区分。 */
    public String getApproveDate() { return approveDate; }

    /** 读取创建者.登录名（create_user_no）；缺失/null和未知字段可由getSource区分。 */
    public String getCreateUserNo() { return createUserNo; }

    /** 读取创建者.用户名（create_user_name）；缺失/null和未知字段可由getSource区分。 */
    public String getCreateUserName() { return createUserName; }

    /** 读取创建日期（create_date）；缺失/null和未知字段可由getSource区分。 */
    public String getCreateDate() { return createDate; }

    /** 读取最后修改者.登录名（last_modify_user_no）；缺失/null和未知字段可由getSource区分。 */
    public String getLastModifyUserNo() { return lastModifyUserNo; }

    /** 读取最后修改者.用户名（last_modify_user_name）；缺失/null和未知字段可由getSource区分。 */
    public String getLastModifyUserName() { return lastModifyUserName; }

    /** 读取最后修改日期（last_modify_date）；缺失/null和未知字段可由getSource区分。 */
    public String getLastModifyDate() { return lastModifyDate; }

    /** 读取修改者.登录名（modify_user_no）；缺失/null和未知字段可由getSource区分。 */
    public String getModifyUserNo() { return modifyUserNo; }

    /** 读取修改者.用户名（modify_user_name）；缺失/null和未知字段可由getSource区分。 */
    public String getModifyUserName() { return modifyUserName; }

    /** 读取修改日期（modify_date）；缺失/null和未知字段可由getSource区分。 */
    public String getModifyDate() { return modifyDate; }

    /** 读取采购退货单单身（purchase_return_detail）；缺失/null和未知字段可由getSource区分。 */
    public List<PurchaseReturnReadResponseDataPurchaseReturnD> getPurchaseReturnDetail() { return purchaseReturnDetail; }

}
