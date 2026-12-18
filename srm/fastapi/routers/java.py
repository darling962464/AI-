"""SpringBoot 服务调用"""
from fastapi import APIRouter  # FastAPI: 路由器

from core.java_client import java_get  # 项目内: SpringBoot 调用客户端

router = APIRouter(tags=["java"])  # 模块路由器(无前缀)


@router.get("/java/ping")  # 测试接口(公开, 验证 FastAPI -> SpringBoot 反向链路)
def ping_java():
    """测试: 通过 FastAPI 调用 SpringBoot 的 "/" 接口

    浏览器访问 http://localhost:8000/java/ping 即可验证反向链路
    """
    return java_get("/")  # 两边结构一致, 把SpringBoot的 {code:200, msg:...} 原样透传
