"""
模型工厂: 全项目唯一"认识模型厂商"的文件

换模型只改 fastapi/.env 的四个 LLM_ 变量(见 core/config.py), 业务代码一行不用动:
- 同厂商换更强模型(deepseek-flash -> deepseek-v4-pro) -> 只改 LLM_MODEL
- 换 OpenAI/通义/智谱/Moonshot/Ollama/vLLM -> 改四个 LLM_ 变量
- 换 Anthropic/Gemini 这种非 OpenAI 兼容协议的 -> 只改本文件, 加一个分支

规矩: 别的文件一律 from agent.llm_client import get_llm, 禁止在别处 import ChatOpenAI。
换之前确认新模型支持"工具调用"和"结构化输出"(搭智能体和总控选路都靠这两样)。
"""
from langchain_openai import ChatOpenAI  # 第三方: OpenAI 兼容协议的模型客户端, 各家共用

from core.config import settings  # 项目内: 配置(.env 里的四个 LLM_ 变量)

_llm = None  # 模块级单例: 全项目共用一份客户端(自带连接池), 不要每次调用都新建


def get_llm() -> ChatOpenAI:
    """取模型客户端(全项目共用一份); 换模型只改 .env 的四个 LLM_ 变量"""
    global _llm
    if _llm is not None:  # 已经造过就直接复用, 不重复建
        return _llm
    # DeepSeek 专属参数: 思考模式默认开启, 而带工具的请求必须把 reasoning_content 原样回传,
    # 不回传会直接 400, 所以这里统一关掉; 换别家时传 None, 不带这个参数
    extra = {"thinking": {"type": "disabled"}} if settings.llm_provider == "deepseek" else None
    _llm = ChatOpenAI(
        model=settings.llm_model,  # 模型名(如 deepseek-flash)
        api_key=settings.llm_api_key,  # 密钥(只存在 .env, 不写进代码)
        base_url=settings.llm_api_base,  # 接口地址, 直接取 .env 的 LLM_API_BASE
        temperature=0.2,  # 温度调低: 采购场景要稳, 不要模型自由发挥
        max_tokens=4000,  # 单次回答上限: 够放一张比价表
        timeout=60,  # 超时60秒(这个参数在库里对应 request_timeout, 写法照旧)
        max_retries=2,  # 网络抖动自动重试2次
        use_responses_api=False,  # 强制走 /chat/completions, 兼容性最好
        extra_body=extra,  # 上面那包厂商专属参数, 没有就是 None
    )
    return _llm
