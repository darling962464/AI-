package com.fast.system.service.impl;

import com.fast.system.domain.AjaxResult;
import com.fast.system.service.IPythonService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Python(FastAPI) 服务调用 service 实现
 */
@Service
public class PythonServiceImpl implements IPythonService {

    /**
     * "专线电话": 由 RestClientConfig.pythonRestClient() 创建, 指向 http://localhost:8000
     * @Resource 默认按名称注入, 字段名与 Bean 方法名保持一致即可匹配
     */
    @Resource
    private RestClient pythonRestClient;

    @Override
    public AjaxResult pingPython() {
        try {
            //两个后端的响应结构完全一致(都是 {code, msg} / {code, msg, data}),
            //所以可以直接把 FastAPI 返回的 JSON 反序列化成 AjaxResult, 原样透传给前端
            //AjaxResult 本质是 HashMap, Jackson 会把 code/msg 等键值自动填进去
            return pythonRestClient.get()
                    .uri("/")       //相对路径, 自动拼成 http://localhost:8000/
                    .retrieve()     //HTTP 非 2xx 状态码(如404/500)时自动抛异常
                    .body(AjaxResult.class);
        } catch (RestClientResponseException e) {
            //FastAPI 返回了 4xx/5xx(如401/500): 错误体仍是统一结构 {code, msg}
            //必须放在 RestClientException 之前捕获(它是子类), 否则具体提示会丢失
            try {
                AjaxResult pythonError = e.getResponseBodyAs(AjaxResult.class); //把错误体解析成集合
                if (pythonError != null) {
                    return pythonError; //原样透传 FastAPI 的错误结构和文案
                }
            } catch (RestClientException ignored) {
                //错误体不是标准JSON(如网关HTML页面), 落到下方通用兜底
            }
            return AjaxResult.error("Python 服务调用失败: HTTP " + e.getStatusCode().value());
        } catch (RestClientException e) {
            //连响应都没有(服务未启动/超时等网络层错误): 只能给通用兜底
            //必须兜住异常, 否则前端只能收到一个无法解读的500错误
            return AjaxResult.error("Python 服务调用失败: " + e.getMessage());
        }
    }
}
