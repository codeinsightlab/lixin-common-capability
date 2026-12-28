package com.lixin.capability.digiwin.e10.response.po;

import com.fasterxml.jackson.annotation.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.lixin.capability.digiwin.e10.E10ManualMapping;
import com.lixin.capability.digiwin.e10.response.E10ObservedRecord;
import java.math.BigDecimal;
import java.math.BigInteger;

/** OAPI_PO_PURCHASE_RETURN Query，隐藏列若返回可从getSource读取；未指定类型的标量默认使用String；原始对象/未知字段始终保留，不推定必填。 */
// 件数允许 JSON 数字和文本，保留 String getter 和原始节点。
@E10ManualMapping("400bcdb02955870bbe030694867267916136418a49eec961f8746b4d52838c95")
@JsonAutoDetect(fieldVisibility = JsonAutoDetect.Visibility.NONE, getterVisibility = JsonAutoDetect.Visibility.NONE,
        isGetterVisibility = JsonAutoDetect.Visibility.NONE, setterVisibility = JsonAutoDetect.Visibility.NONE)
public final class PurchaseReturnQueryRow extends E10ObservedRecord {
    /** 采购域编号；外部字段om_region_id。 */
    @JsonProperty("om_region_id") private final String omRegionId;
    /** 采购域名称；外部字段supply_center_name。 */
    @JsonProperty("supply_center_name") private final String supplyCenterName;
    /** 单据类型；外部字段doc_type_name。 */
    @JsonProperty("doc_type_name") private final String docTypeName;
    /** 单号；外部字段doc_no。 */
    @JsonProperty("doc_no") private final String docNo;
    /** 单据日期；外部字段doc_date。 */
    @JsonProperty("doc_date") private final String docDate;
    /** 退货日期；外部字段return_date。 */
    @JsonProperty("return_date") private final String returnDate;
    /** 工厂/储运；外部字段plant_name。 */
    @JsonProperty("plant_name") private final String plantName;
    /** 供应商简称；外部字段supplier_name。 */
    @JsonProperty("supplier_name") private final String supplierName;
    /** 审核；外部字段approve_status。 */
    @JsonProperty("approve_status") private final String approveStatus;
    /** 结算公司；外部字段company_name。 */
    @JsonProperty("company_name") private final String companyName;
    /** 工厂/储运地址；外部字段supplier_address。 */
    @JsonProperty("supplier_address") private final String supplierAddress;
    /** 工厂/储运联系人；外部字段supplier_contact_person。 */
    @JsonProperty("supplier_contact_person") private final String supplierContactPerson;
    /** 币种编号；外部字段currency_no。 */
    @JsonProperty("currency_no") private final String currencyNo;
    /** 币种名称；外部字段currency_name。 */
    @JsonProperty("currency_name") private final String currencyName;
    /** 汇率；外部字段exchange_rate。 */
    @JsonProperty("exchange_rate") private final BigDecimal exchangeRate;
    /** 含税；外部字段tax_included。 */
    @JsonProperty("tax_included") private final Boolean taxIncluded;
    /** 付款条件；外部字段payment_term_name。 */
    @JsonProperty("payment_term_name") private final String paymentTermName;
    /** 运输方式；外部字段delivery_term_description。 */
    @JsonProperty("delivery_term_description") private final String deliveryTermDescription;
    /** 协同关系；外部字段supply_synergy_name。 */
    @JsonProperty("supply_synergy_name") private final String supplySynergyName;
    /** 结算地址；外部字段settlement_address。 */
    @JsonProperty("settlement_address") private final String settlementAddress;
    /** 结算联系人；外部字段settlement_contact_person。 */
    @JsonProperty("settlement_contact_person") private final String settlementContactPerson;
    /** 可抵扣VAT标识；外部字段deductible_value_added_tax_flag。 */
    @JsonProperty("deductible_value_added_tax_flag") private final Boolean deductibleValueAddedTaxFlag;
    /** 件数；外部字段pieces。 */
    @JsonProperty("pieces") private final String pieces;
    /** 备注；外部字段remark。 */
    @JsonProperty("remark") private final String remark;
    /** 退货方式；外部字段return_mode。 */
    @JsonProperty("return_mode") private final String returnMode;
    /** 退货说明；外部字段return_reason。 */
    @JsonProperty("return_reason") private final String returnReason;
    /** 结算供应商全称；外部字段supplier_full_name。 */
    @JsonProperty("supplier_full_name") private final String supplierFullName;
    /** 结算供应商编号；外部字段settlement_supplier_no。 */
    @JsonProperty("settlement_supplier_no") private final String settlementSupplierNo;
    /** 结算供应商简称；外部字段settlement_supplier_name。 */
    @JsonProperty("settlement_supplier_name") private final String settlementSupplierName;
    /** 发票种类；外部字段tax_invoice_category_name。 */
    @JsonProperty("tax_invoice_category_name") private final String taxInvoiceCategoryName;
    /** 单据性质；外部字段doc_property。 */
    @JsonProperty("doc_property") private final String docProperty;
    /** 直接结账；外部字段direct_settlement。 */
    @JsonProperty("direct_settlement") private final Boolean directSettlement;
    /** 出库状态；外部字段stock_out_status。 */
    @JsonProperty("stock_out_status") private final String stockOutStatus;
    /** 当前可结算；外部字段can_current_settlement。 */
    @JsonProperty("can_current_settlement") private final Boolean canCurrentSettlement;
    /** 随货附票；外部字段attached_invoice_with_goods。 */
    @JsonProperty("attached_invoice_with_goods") private final Boolean attachedInvoiceWithGoods;
    /** 供应商编号；外部字段supplier_no。 */
    @JsonProperty("supplier_no") private final String supplierNo;
    /** 后道退回；外部字段after_routing_return。 */
    @JsonProperty("after_routing_return") private final Boolean afterRoutingReturn;
    /** 整单协同；外部字段whole_teamwork。 */
    @JsonProperty("whole_teamwork") private final Boolean wholeTeamwork;
    /** 抛转单号；外部字段generate_doc_no。 */
    @JsonProperty("generate_doc_no") private final String generateDocNo;
    /** 抛转状态；外部字段throw_status。 */
    @JsonProperty("throw_status") private final Boolean throwStatus;
    /** 最终供应商编号；外部字段final_supplier_no。 */
    @JsonProperty("final_supplier_no") private final String finalSupplierNo;
    /** 最终供应商简称；外部字段final_supplier_name。 */
    @JsonProperty("final_supplier_name") private final String finalSupplierName;
    /** 单据类型；外部字段doc_type_no。 */
    @JsonProperty("doc_type_no") private final String docTypeNo;
    /** 登录名；外部字段approver_no。 */
    @JsonProperty("approver_no") private final String approverNo;
    /** 用户名；外部字段approver_name。 */
    @JsonProperty("approver_name") private final String approverName;
    /** 修改日期；外部字段approve_date。 */
    @JsonProperty("approve_date") private final String approveDate;
    /** 登录名；外部字段create_user_no。 */
    @JsonProperty("create_user_no") private final String createUserNo;
    /** 用户名；外部字段create_user_name。 */
    @JsonProperty("create_user_name") private final String createUserName;
    /** 创建日期；外部字段create_date。 */
    @JsonProperty("create_date") private final String createDate;
    /** 登录名；外部字段last_modify_user_no。 */
    @JsonProperty("last_modify_user_no") private final String lastModifyUserNo;
    /** 用户名；外部字段last_modify_user_name。 */
    @JsonProperty("last_modify_user_name") private final String lastModifyUserName;
    /** 最后修改日期；外部字段last_modify_date。 */
    @JsonProperty("last_modify_date") private final String lastModifyDate;
    /** 登录名；外部字段modify_user_no。 */
    @JsonProperty("modify_user_no") private final String modifyUserNo;
    /** 用户名；外部字段modify_user_name。 */
    @JsonProperty("modify_user_name") private final String modifyUserName;
    /** 修改日期；外部字段modify_date。 */
    @JsonProperty("modify_date") private final String modifyDate;
    /** 工厂/储运编号；外部字段om_site_id。 */
    @JsonProperty("om_site_id") private final String omSiteId;

    private PurchaseReturnQueryRow(JsonNode node) {
        super(node);
        omRegionId = text("om_region_id");
        supplyCenterName = text("supply_center_name");
        docTypeName = text("doc_type_name");
        docNo = text("doc_no");
        docDate = text("doc_date");
        returnDate = text("return_date");
        plantName = text("plant_name");
        supplierName = text("supplier_name");
        approveStatus = text("approve_status");
        companyName = text("company_name");
        supplierAddress = text("supplier_address");
        supplierContactPerson = text("supplier_contact_person");
        currencyNo = text("currency_no");
        currencyName = text("currency_name");
        exchangeRate = decimal("exchange_rate");
        taxIncluded = bool("tax_included");
        paymentTermName = text("payment_term_name");
        deliveryTermDescription = text("delivery_term_description");
        supplySynergyName = text("supply_synergy_name");
        settlementAddress = text("settlement_address");
        settlementContactPerson = text("settlement_contact_person");
        deductibleValueAddedTaxFlag = bool("deductible_value_added_tax_flag");
        pieces = numberText("pieces");
        remark = text("remark");
        returnMode = text("return_mode");
        returnReason = text("return_reason");
        supplierFullName = text("supplier_full_name");
        settlementSupplierNo = text("settlement_supplier_no");
        settlementSupplierName = text("settlement_supplier_name");
        taxInvoiceCategoryName = text("tax_invoice_category_name");
        docProperty = text("doc_property");
        directSettlement = bool("direct_settlement");
        stockOutStatus = text("stock_out_status");
        canCurrentSettlement = bool("can_current_settlement");
        attachedInvoiceWithGoods = bool("attached_invoice_with_goods");
        supplierNo = text("supplier_no");
        afterRoutingReturn = bool("after_routing_return");
        wholeTeamwork = bool("whole_teamwork");
        generateDocNo = text("generate_doc_no");
        throwStatus = bool("throw_status");
        finalSupplierNo = text("final_supplier_no");
        finalSupplierName = text("final_supplier_name");
        docTypeNo = text("doc_type_no");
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
        omSiteId = text("om_site_id");
    }

    /** 从单个原始对象构造只读视图；不触发HTTP。 */
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    public static PurchaseReturnQueryRow from(JsonNode node) { return new PurchaseReturnQueryRow(node); }

    /** 读取采购域编号（om_region_id）；缺失/null和未知字段可由getSource区分。 */
    public String getOmRegionId() { return omRegionId; }

    /** 读取采购域名称（supply_center_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplyCenterName() { return supplyCenterName; }

    /** 读取单据类型（doc_type_name）；缺失/null和未知字段可由getSource区分。 */
    public String getDocTypeName() { return docTypeName; }

    /** 读取单号（doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getDocNo() { return docNo; }

    /** 读取单据日期（doc_date）；缺失/null和未知字段可由getSource区分。 */
    public String getDocDate() { return docDate; }

    /** 读取退货日期（return_date）；缺失/null和未知字段可由getSource区分。 */
    public String getReturnDate() { return returnDate; }

    /** 读取工厂/储运（plant_name）；缺失/null和未知字段可由getSource区分。 */
    public String getPlantName() { return plantName; }

    /** 读取供应商简称（supplier_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierName() { return supplierName; }

    /** 读取审核（approve_status）；缺失/null和未知字段可由getSource区分。 */
    public String getApproveStatus() { return approveStatus; }

    /** 读取结算公司（company_name）；缺失/null和未知字段可由getSource区分。 */
    public String getCompanyName() { return companyName; }

    /** 读取工厂/储运地址（supplier_address）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierAddress() { return supplierAddress; }

    /** 读取工厂/储运联系人（supplier_contact_person）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierContactPerson() { return supplierContactPerson; }

    /** 读取币种编号（currency_no）；缺失/null和未知字段可由getSource区分。 */
    public String getCurrencyNo() { return currencyNo; }

    /** 读取币种名称（currency_name）；缺失/null和未知字段可由getSource区分。 */
    public String getCurrencyName() { return currencyName; }

    /** 读取汇率（exchange_rate）；缺失/null和未知字段可由getSource区分。 */
    public BigDecimal getExchangeRate() { return exchangeRate; }

    /** 读取含税（tax_included）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getTaxIncluded() { return taxIncluded; }

    /** 读取付款条件（payment_term_name）；缺失/null和未知字段可由getSource区分。 */
    public String getPaymentTermName() { return paymentTermName; }

    /** 读取运输方式（delivery_term_description）；缺失/null和未知字段可由getSource区分。 */
    public String getDeliveryTermDescription() { return deliveryTermDescription; }

    /** 读取协同关系（supply_synergy_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplySynergyName() { return supplySynergyName; }

    /** 读取结算地址（settlement_address）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementAddress() { return settlementAddress; }

    /** 读取结算联系人（settlement_contact_person）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementContactPerson() { return settlementContactPerson; }

    /** 读取可抵扣VAT标识（deductible_value_added_tax_flag）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getDeductibleValueAddedTaxFlag() { return deductibleValueAddedTaxFlag; }

    /** 读取件数（pieces）；缺失/null和未知字段可由getSource区分。 */
    public String getPieces() { return pieces; }

    /** 读取备注（remark）；缺失/null和未知字段可由getSource区分。 */
    public String getRemark() { return remark; }

    /** 读取退货方式（return_mode）；缺失/null和未知字段可由getSource区分。 */
    public String getReturnMode() { return returnMode; }

    /** 读取退货说明（return_reason）；缺失/null和未知字段可由getSource区分。 */
    public String getReturnReason() { return returnReason; }

    /** 读取结算供应商全称（supplier_full_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierFullName() { return supplierFullName; }

    /** 读取结算供应商编号（settlement_supplier_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementSupplierNo() { return settlementSupplierNo; }

    /** 读取结算供应商简称（settlement_supplier_name）；缺失/null和未知字段可由getSource区分。 */
    public String getSettlementSupplierName() { return settlementSupplierName; }

    /** 读取发票种类（tax_invoice_category_name）；缺失/null和未知字段可由getSource区分。 */
    public String getTaxInvoiceCategoryName() { return taxInvoiceCategoryName; }

    /** 读取单据性质（doc_property）；缺失/null和未知字段可由getSource区分。 */
    public String getDocProperty() { return docProperty; }

    /** 读取直接结账（direct_settlement）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getDirectSettlement() { return directSettlement; }

    /** 读取出库状态（stock_out_status）；缺失/null和未知字段可由getSource区分。 */
    public String getStockOutStatus() { return stockOutStatus; }

    /** 读取当前可结算（can_current_settlement）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getCanCurrentSettlement() { return canCurrentSettlement; }

    /** 读取随货附票（attached_invoice_with_goods）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getAttachedInvoiceWithGoods() { return attachedInvoiceWithGoods; }

    /** 读取供应商编号（supplier_no）；缺失/null和未知字段可由getSource区分。 */
    public String getSupplierNo() { return supplierNo; }

    /** 读取后道退回（after_routing_return）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getAfterRoutingReturn() { return afterRoutingReturn; }

    /** 读取整单协同（whole_teamwork）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getWholeTeamwork() { return wholeTeamwork; }

    /** 读取抛转单号（generate_doc_no）；缺失/null和未知字段可由getSource区分。 */
    public String getGenerateDocNo() { return generateDocNo; }

    /** 读取抛转状态（throw_status）；缺失/null和未知字段可由getSource区分。 */
    public Boolean getThrowStatus() { return throwStatus; }

    /** 读取最终供应商编号（final_supplier_no）；缺失/null和未知字段可由getSource区分。 */
    public String getFinalSupplierNo() { return finalSupplierNo; }

    /** 读取最终供应商简称（final_supplier_name）；缺失/null和未知字段可由getSource区分。 */
    public String getFinalSupplierName() { return finalSupplierName; }

    /** 读取单据类型（doc_type_no）；缺失/null和未知字段可由getSource区分。 */
    public String getDocTypeNo() { return docTypeNo; }

    /** 读取登录名（approver_no）；缺失/null和未知字段可由getSource区分。 */
    public String getApproverNo() { return approverNo; }

    /** 读取用户名（approver_name）；缺失/null和未知字段可由getSource区分。 */
    public String getApproverName() { return approverName; }

    /** 读取修改日期（approve_date）；缺失/null和未知字段可由getSource区分。 */
    public String getApproveDate() { return approveDate; }

    /** 读取登录名（create_user_no）；缺失/null和未知字段可由getSource区分。 */
    public String getCreateUserNo() { return createUserNo; }

    /** 读取用户名（create_user_name）；缺失/null和未知字段可由getSource区分。 */
    public String getCreateUserName() { return createUserName; }

    /** 读取创建日期（create_date）；缺失/null和未知字段可由getSource区分。 */
    public String getCreateDate() { return createDate; }

    /** 读取登录名（last_modify_user_no）；缺失/null和未知字段可由getSource区分。 */
    public String getLastModifyUserNo() { return lastModifyUserNo; }

    /** 读取用户名（last_modify_user_name）；缺失/null和未知字段可由getSource区分。 */
    public String getLastModifyUserName() { return lastModifyUserName; }

    /** 读取最后修改日期（last_modify_date）；缺失/null和未知字段可由getSource区分。 */
    public String getLastModifyDate() { return lastModifyDate; }

    /** 读取登录名（modify_user_no）；缺失/null和未知字段可由getSource区分。 */
    public String getModifyUserNo() { return modifyUserNo; }

    /** 读取用户名（modify_user_name）；缺失/null和未知字段可由getSource区分。 */
    public String getModifyUserName() { return modifyUserName; }

    /** 读取修改日期（modify_date）；缺失/null和未知字段可由getSource区分。 */
    public String getModifyDate() { return modifyDate; }

    /** 读取工厂/储运编号（om_site_id）；缺失/null和未知字段可由getSource区分。 */
    public String getOmSiteId() { return omSiteId; }

}
