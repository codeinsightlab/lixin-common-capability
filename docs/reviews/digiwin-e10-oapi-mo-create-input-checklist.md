# OAPI_MO 创建接口资料收集清单

日期：2026-10-17。来源：根目录CSV/JSON的OAPI_MO/Create，共7项。本轮只收集资料，不调用创建、审核、删除、更新、作废或反审核。

## 创建清单

| 编号 | catalog类型 | 说明 | 完整服务名 | 资料状态 |
| --- | --- | --- | --- | --- |
| 1 | OAPI_MO_MO | 创建工单 | `e10.oapi.wo.data.create` | 待提供 |
| 2 | OAPI_MO_MO_CHANGE | 创建工单变更单 | `e10.oapi.wo.change.data.create` | 待提供 |
| 3 | OAPI_MO_MO_RECEIPT | 创建生产入库单 | `e10.oapi.wo.receipt.data.create` | 待提供 |
| 4 | OAPI_MO_ISSUE_RECEIPT | 创建领/退料单 | `e10.oapi.picking.return.data.create` | 待提供 |
| 5 | OAPI_MO_ISSUE_RECEIPT_REQ | 创建领料申请单 | `e10.oapi.issue.receipt.req.data.create` | 待提供 |
| 6 | OAPI_MO_SF_DATA_COLLECT | 创建生产资料收集单 | `e10.oapi.production.data.collect.data.create` | 待提供 |
| 7 | OAPI_MO_MFG_QC_RESULT | 创建维护工单质检业务 | `e10.oapi.wo.mfg.qc.result.data.create` | 待提供 |

MATERIAL_SHIFT、MO_RECEIPT_REQUISTION、MO_RECEIPT_TO_ISSUE、MO_SPLIT在当前catalog没有Create入口，不补猜服务名。已有Update入口不在本创建清单内。

## 每项请整理的资料

1. 官方工具/文档中的完整请求Body，保留std_data.parameter及datas原样结构；使用实际外部alias，不用Java属性名替代。
2. 同一服务的成功响应完整结构，包含execution、parameter和所有success项；没有样例则标“缺成功样例”，不补猜返回单号字段。
3. 如有现成失败/部分成功响应，也请保留所有error项的message/data结构；token_id、业务值和完整服务端堆栈脱敏。
4. 已确认的必填字段、明细层级、外部别名、JSON类型、可空规则及枚举说明；未知内容标“待确认”。
5. 是否需要dataExchangeProjectID及其来源；catalog默认记录不代表必须发送。
6. 资料来源与适用版本/测试账套说明，不提供账号、密码、digi-key、Token或其他凭据。

优先整理已有官方文档、工具导出或测试样例，无需为本清单向真实账套创建单据。

## 已确认与待验证的边界

- 用户确认：审核、删除的单据键外部别名为`DOC_NO`，Java属性docNo用注解映射。
- 不将该结论推广为Create字段、返回单号别名或所有Read的键结构；第一轮Read使用DOC_NO候选均逐项失败，尚未证明其可用。
- execution.code=0且result.error非空仍是逐项业务失败。工单错误中的wo_detail等属于业务data，不写进公共错误DTO。

## 一次性提交模板

按上表编号逐项使用：

```text
编号/服务名：
来源/版本：
请求Body（脱敏）：
成功Response（脱敏；没有则写缺少）：
失败或部分成功Response（可选）：
已确认必填/类型/明细规则：
dataExchangeProjectID是否需要：
仍不确定的字段：
```
