"""Read the offline service index, Java routes and generated DTO manifest. No imports into ERP."""
import argparse
import json
import re
from pathlib import Path

from e10_contracts import split_query_fields

ROOT = Path(__file__).resolve().parents[1]
DOC = ROOT / "docs/contracts/digiwin-e10"
JAVA = ROOT / "lixin-common-capability-digiwin-e10/src/main/java/com/lixin/capability/digiwin/e10"
# Customer terminology selects candidates, not a document type, permission or stock policy.
HINTS = {"普通出库": "OAPI_IM_TRANSACTION_DOC", "实时库存": "OAPI_IM_ITEM_WAREHOUSE_BIN"}


def load(path):
    return json.loads(path.read_text(encoding="utf-8"))


def lookup(group, term, operation):
    for entry in load(DOC / "index.json")["groups"]:
        name = entry["group"]
        if group and group.upper() != name:
            continue
        rows = load(DOC / entry["index"])["services"]
        for row in rows:
            if operation and operation.lower() != row["operation"].lower():
                continue
            text = " ".join(row[k] for k in ("description", "service", "type"))
            if term.lower() in text.lower():
                yield name, row


def route(group, row):
    sub = group.split("_", 1)[1].lower()
    root = JAVA / "gateway" / ("Oapi" + sub.capitalize() + "Gateway.java")
    access = re.search(r"选择" + re.escape(row["type"]) + r"，[^\n]+\n +public (\w+) (\w+)\(",
                       root.read_text(encoding="utf-8"))
    if not access:
        raise ValueError("Missing Java accessor for " + row["type"])
    leaf = JAVA / "gateway" / sub / (access[1] + ".java")
    method = re.search(r'serviceName = "' + re.escape(row["service"]) +
                       r'"[^\n]+\n +public (\S+) (\w+)\((\w+) request\)', leaf.read_text(encoding="utf-8"))
    if not method:
        raise ValueError("Missing Java operation for " + row["service"])
    request, record = method[3], method[1].split("<")[1][:-1]
    def source(folder, name):
        path = JAVA / folder / sub / (name + ".java")
        if not path.exists():
            path = JAVA / folder / (name + ".java")
        return str(path.relative_to(ROOT)) if path.is_file() else None

    info = dict(gatewayClass=leaf.stem, requestClass=request, requestSource=source("request", request),
                recordClass=record, recordSource=source("response", record),
                responseClass=method[1], responseSource=source("response", method[1].split("<")[0]))
    batch = f"{method[1]} {method[2]}(List<{request}> requests)"
    if batch in leaf.read_text(encoding="utf-8"):
        info["batchSignature"] = batch
    return dict(**info, call=f"registry.get({leaf.stem}.class).{method[2]}(request)",
                grouped=f"registry.get({root.stem}.class).{access[2]}().{method[2]}(request)",
                signature=f"{method[1]} {method[2]}({method[3]} request)", gateway=str(leaf.relative_to(ROOT)))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("term", nargs="?", default="", help="中文名称、对象名或 serviceName")
    parser.add_argument("--group", help="如 OAPI_PO")
    parser.add_argument("--operation", "-o", help="Query / Read / Create / Confirm 等")
    parser.add_argument("--fields", action="store_true", help="单条命中时输出生成的字段和路径")
    args = parser.parse_args()
    if not args.term and not args.group:
        parser.error("请提供检索词或 --group")
    term = HINTS.get(args.term, args.term)
    hits = list(lookup(args.group, term, args.operation))
    exact = [(g, r) for g, r in hits if term.upper() in
             (r["type"], r["type"][len(g)+1:], r["service"].upper())]
    hits = exact or hits
    if not hits:
        parser.error("离线索引未命中，请检查对象名、分组和操作")
    if args.fields and len(hits) != 1:
        parser.error("字段查询需要唯一匹配，请限定分组、对象及操作或提供完整服务名")
    for group, row in hits:
        java = route(group, row)
        if not args.fields:
            print(row["type"], row["description"], row["operation"], row["service"], java["call"], sep="\t")
            continue
        model = load(ROOT / "scripts/e10-generated-contracts.json")
        section = next(g for g in model["groups"] if g["group"] == group)
        dto = next((t for t in section["types"] if t["type"] == row["type"]), None)
        result = dict(index=row, java=java, sourceSha256=model["sourceSha256"],
                      scope="离线定义和生成模型，非目标环境开放或实测证明。请核对 Skill 的已知缺口。")
        result["source"] = dict(archive=str((DOC / "source/IntegrationObjects.zip").relative_to(ROOT)),
                                service=load(DOC / ("groups/" + group + ".json"))["member"],
                                model="IntegrationObjects/" + row["type"] + "/" if dto else None)
        if not dto:
            result["gap"] = "缺少独立模型，记录为 JsonNode"
        elif row["operation"] == "Query":
            if dto.get("manualMapping"):
                result["manualMapping"] = True
            visible, hidden = split_query_fields(dto["queryFields"])
            result.update(queryClass=dto["queryClass"], queryFields=visible, hiddenQueryFields=hidden,
                          hiddenAccess="Visible=False 列无 Java 属性，若返回可通过 getSource().get(alias) 读取。")
        else:
            operation = next(o for o in dto["operations"] if o["service"] == row["service"])
            for direction in ("request", "response"):
                for node in operation[direction]:
                    path = JAVA / direction / group[5:].lower() / (node["className"] + ".java")
                    if not path.is_file():
                        raise ValueError("Missing model " + node["className"])
                    node["source"] = str(path.relative_to(ROOT))
            result.update(exchange=operation)
        print(json.dumps(result, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
