package com.fast.system.controller;

import com.fast.system.domain.AjaxResult;
import com.fast.system.service.IPythonService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Python(FastAPI) 服务调用控制器
 * 提供 SpringBoot -> FastAPI 链路的测试入口
 */
@RestController //标记这个类是一个REST API控制器 (它会自动把返回值转换为json格式)
@RequestMapping("/python")
public class PythonController extends BaseController {

    @Resource
    private IPythonService pythonService;

    /**
     * 测试接口: 通过 SpringBoot 调用 FastAPI 的 "/" 接口
     * 浏览器直接访问 http://localhost:8080/python/ping 即可验证双后端链路
     */
    @GetMapping("/ping")
    public AjaxResult ping() {
        return pythonService.pingPython();
    }
}
