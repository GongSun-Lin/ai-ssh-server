#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
调用本地 Ollama 的 bge-m3 模型，生成可直接插入 pgvector 的示例 SQL。

为什么需要脚本：
  pgvector 里的 vector 必须由与线上查询完全相同的 Embedding 模型生成。
  手写随机向量虽然能插入，但语义检索结果会完全不可用。

前置条件：
  1. Ollama 已启动：ollama serve
  2. 已拉取模型：ollama pull bge-m3
  3. 本机可访问 http://localhost:11434

用法：
  python generate_pgvector_sample_sql.py

可选环境变量：
  OLLAMA_BASE_URL           默认 http://localhost:11434
  RAG_EMBEDDING_MODEL       默认 bge-m3:latest
  RAG_EMBEDDING_DIMENSIONS  默认 1024（bge-m3 固定输出 1024 维）
  PG_SCHEMA                 默认 public
  PG_TABLE                  默认 ai_agent_knowledge
  OUTPUT_FILE               默认 sample_vectors.sql
"""

import json
import os
import sys
import urllib.error
import urllib.request

OLLAMA_BASE_URL = os.getenv("OLLAMA_BASE_URL", "http://localhost:11434").rstrip("/")
# 兼容误填成 OpenAI 兼容路径的情况：http://localhost:11434/v1 -> http://localhost:11434
if OLLAMA_BASE_URL.endswith("/v1"):
    OLLAMA_BASE_URL = OLLAMA_BASE_URL[:-3]

MODEL = os.getenv("RAG_EMBEDDING_MODEL", "bge-m3:latest")
DIMENSIONS = int(os.getenv("RAG_EMBEDDING_DIMENSIONS", "1024"))
SCHEMA = os.getenv("PG_SCHEMA", "public")
TABLE = os.getenv("PG_TABLE", "ai_agent_knowledge")
OUTPUT_FILE = os.getenv("OUTPUT_FILE", "sample_vectors.sql")

# 示例文档：覆盖报销、年假、VPN、信息安全、入职、会议室、调休、采购
DOCUMENTS = [
    {
        "id": "11111111-1111-1111-1111-111111111111",
        "content": (
            "差旅报销流程：员工需在费用发生后 30 天内，在 OA 系统提交差旅报销单，"
            "并上传发票、行程单和住宿水单。直属主管审批后，财务部复核，"
            "审核通过后 5 个工作日内打款到工资卡。超期 30 天的报销需要部门总监特批。"
        ),
        "metadata": {"source": "hr/expense.md", "title": "差旅报销流程", "department": "财务部"},
    },
    {
        "id": "22222222-2222-2222-2222-222222222222",
        "content": (
            "年假制度：员工入职满 1 年享有 5 天年假，满 3 年享有 10 天，满 5 年享有 15 天。"
            "年假需提前 3 个工作日在 OA 提交申请，由部门负责人审批。"
            "当年度年假可顺延至次年 3 月 31 日，逾期未休视为放弃。"
        ),
        "metadata": {"source": "hr/leave.md", "title": "年假制度", "department": "人力资源部"},
    },
    {
        "id": "33333333-3333-3333-3333-333333333333",
        "content": (
            "远程办公 VPN 使用说明：员工在家办公时，需要通过公司 VPN 连接内网。"
            "VPN 账号为工号，首次登录必须绑定 MFA 动态口令。"
            "连续 5 次密码错误会锁定账号 30 分钟。VPN 仅限本人使用，禁止共享账号。"
        ),
        "metadata": {"source": "it/vpn.md", "title": "远程办公 VPN 使用说明", "department": "信息技术部"},
    },
    {
        "id": "44444444-4444-4444-4444-444444444444",
        "content": (
            "信息安全与数据外发规范：禁止将客户数据、合同、源代码上传到个人网盘、"
            "个人邮箱或公共 AI 工具。确需外发的文件必须加密，并通过 OA 信息安全审批流程。"
            "违反规定造成数据泄露的，将按公司信息安全管理制度追责。"
        ),
        "metadata": {"source": "security/data-export.md", "title": "信息安全与数据外发规范", "department": "信息安全部"},
    },
    {
        "id": "55555555-5555-5555-5555-555555555555",
        "content": (
            "新员工入职指引：入职当天 9:30 到公司 3 楼人力资源部前台报到，"
            "携带身份证原件、学历证明、银行卡和离职证明。"
            "IT 部门会发放笔记本电脑、门禁卡和邮箱账号。"
            "入职第一周需完成新员工培训和信息安全考试。"
        ),
        "metadata": {"source": "hr/onboarding.md", "title": "新员工入职指引", "department": "人力资源部"},
    },
    {
        "id": "66666666-6666-6666-6666-666666666666",
        "content": (
            "会议室预订规则：通过 OA 会议室模块预订，最多可提前 7 天，"
            "单次预订时长不超过 2 小时。会议开始后 15 分钟无人使用，系统会自动释放会议室。"
            "需要长期占用大会议室时，请提前联系行政部。"
        ),
        "metadata": {"source": "admin/meeting-room.md", "title": "会议室预订规则", "department": "行政部"},
    },
    {
        "id": "77777777-7777-7777-7777-777777777777",
        "content": (
            "加班与调休制度：工作日加班满 2 小时可以申请调休，调休需在加班发生后 3 个月内使用。"
            "法定节假日加班按 3 倍工资计算，休息日加班优先安排调休。"
            "加班需提前在 OA 提交加班申请，未经审批的加班不计入调休时长。"
        ),
        "metadata": {"source": "hr/overtime.md", "title": "加班与调休制度", "department": "人力资源部"},
    },
    {
        "id": "88888888-8888-8888-8888-888888888888",
        "content": (
            "采购审批权限：单笔采购金额 5000 元以下由部门负责人审批；"
            "5000 元至 50000 元需分管副总审批；超过 50000 元需总经理审批。"
            "所有采购必须先在 OA 提交采购申请，并附至少 3 家供应商报价单。"
        ),
        "metadata": {"source": "finance/purchase.md", "title": "采购审批权限", "department": "财务部"},
    },
]


def request_embeddings(texts):
    """调用 Ollama 原生 /api/embed 批量生成向量。"""
    payload = {
        "model": MODEL,
        "input": texts,
    }
    request = urllib.request.Request(
        url=f"{OLLAMA_BASE_URL}/api/embed",
        data=json.dumps(payload).encode("utf-8"),
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=120) as response:
            body = json.loads(response.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        detail = e.read().decode("utf-8", errors="replace")
        raise SystemExit(f"Ollama 返回 HTTP {e.code}: {detail}")
    except urllib.error.URLError as e:
        raise SystemExit(
            f"无法连接 Ollama ({OLLAMA_BASE_URL})，请确认已执行 ollama serve: {e.reason}"
        )

    embeddings = body.get("embeddings")
    if not embeddings:
        raise SystemExit(f"Ollama 响应缺少 embeddings 字段: {body}")
    return embeddings


def sql_text(value):
    return "'" + str(value).replace("'", "''") + "'"


def sql_vector(vector):
    return "'[" + ",".join(f"{value:.8f}" for value in vector) + "]'::vector"


def main():
    embeddings = request_embeddings([doc["content"] for doc in DOCUMENTS])
    if len(embeddings) != len(DOCUMENTS):
        raise SystemExit(
            f"Embedding 数量不一致: docs={len(DOCUMENTS)}, embeddings={len(embeddings)}"
        )

    actual_dimension = len(embeddings[0])
    if DIMENSIONS > 0 and actual_dimension != DIMENSIONS:
        raise SystemExit(
            f"向量维度不一致: 配置={DIMENSIONS}, Ollama 返回={actual_dimension}；"
            "请确认 ai.rag.embedding.dimensions、bge-m3 以及 pgvector 表维度三者一致"
        )

    lines = [
        "-- 由 generate_pgvector_sample_sql.py 自动生成",
        f"-- ollama={OLLAMA_BASE_URL}, model={MODEL}, dimensions={actual_dimension}",
        f"-- schema={SCHEMA}, table={TABLE}",
        "-- 执行前请确认 ai.rag.embedding.model 与本文件生成时使用的模型一致",
        "BEGIN;",
    ]

    for document, embedding in zip(DOCUMENTS, embeddings):
        metadata = json.dumps(document["metadata"], ensure_ascii=False)
        lines.append(
            f"INSERT INTO {SCHEMA}.{TABLE} (id, content, metadata, embedding)\n"
            f"VALUES (\n"
            f"  {sql_text(document['id'])},\n"
            f"  {sql_text(document['content'])},\n"
            f"  {sql_text(metadata)},\n"
            f"  {sql_vector(embedding)}\n"
            f")\n"
            f"ON CONFLICT (id) DO UPDATE\n"
            f"  SET content = EXCLUDED.content,\n"
            f"      metadata = EXCLUDED.metadata,\n"
            f"      embedding = EXCLUDED.embedding;\n"
        )

    lines.append("COMMIT;")
    with open(OUTPUT_FILE, "w", encoding="utf-8") as file:
        file.write("\n".join(lines))

    print(f"已生成 {OUTPUT_FILE}")
    print(f"文档数: {len(DOCUMENTS)}, 向量维度: {actual_dimension}")
    print("请在 PostgreSQL 中执行该 SQL 后，再向 AI 提问测试。")


if __name__ == "__main__":
    main()
