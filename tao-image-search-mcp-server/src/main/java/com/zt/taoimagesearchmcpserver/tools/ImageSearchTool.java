package com.zt.taoimagesearchmcpserver.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class ImageSearchTool {

    // Pixabay 图片搜索接口
    private static final String API_URL = "https://pixabay.com/api/";

    // Pixabay API 密钥（https://pixabay.com/api/docs/），配置在本地私有的 application-local.yml 中
    private final String apiKey;

    public ImageSearchTool(@Value("${pixabay.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    @Tool(description = "search image from web")
    public String searchImage(@ToolParam(description = "Search query keyword") String query) {
        try {
            return String.join(",", searchMediumImages(query));
        } catch (Exception e) {
            return "Error search image: " + e.getMessage();
        }
    }

    /**
     * 搜索中等尺寸的图片列表
     *
     * @param query 搜索关键词
     * @return 图片地址列表
     */
    public List<String> searchMediumImages(String query) {
        if (StrUtil.isBlank(apiKey)) {
            throw new IllegalStateException("pixabay.api-key is not configured");
        }

        // 设置请求参数（Pixabay 使用 key + q 查询）
        Map<String, Object> params = new HashMap<>();
        params.put("key", apiKey);
        params.put("q", query);
        params.put("image_type", "photo");
        params.put("safesearch", "true");
        params.put("per_page", 20);

        // 发送 GET 请求
        String response = HttpUtil.createGet(API_URL)
                .form(params)
                .execute()
                .body();

        // 解析响应 JSON：hits 数组中每个元素的 webformatURL 为中等尺寸图片地址
        return JSONUtil.parseObj(response)
                .getJSONArray("hits")
                .stream()
                .map(hitObj -> (JSONObject) hitObj)
                .map(hit -> hit.getStr("webformatURL"))
                .filter(StrUtil::isNotBlank)
                .collect(Collectors.toList());
    }
}
