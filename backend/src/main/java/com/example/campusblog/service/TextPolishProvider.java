package com.example.campusblog.service;

import java.util.List;

/**
* AI 文字优化提供者（v2.9.0）。
*
* <p>v2.9.1 起默认实现为 {@link DeepSeekTextPolishProvider}（DeepSeek 大模型，
* 密钥走环境变量 DEEPSEEK_API_KEY）；无密钥/超时/限额/解析失败时自动降级
* 本地智能优化引擎 {@link LocalTextPolishService}。Result.provider 区分来源。</p>
*
* <p>【LLM 接入点】将来用户决定接入大语言模型时，只需新增一个实现本接口的
* Provider（如 LlmTextPolishService，读取环境变量中的 API 密钥调用模型），
* 并通过配置切换注入实现；接口层（POST /api/smart/text-polish）与前端面板
* 无需改动。当前版本不做任何外部调用，网页上也不出现大模型相关占位。</p>
*/
public interface TextPolishProvider {

    /** 优化风格 */
    enum Style {
        /** 优美文艺：意象化表达、句式舒展，适度文采 */
        ELEGANT,
        /** 简洁流畅：去冗余、短句、信息密度高 */
        CONCISE,
        /** 活泼生动：口语活力、感叹与互动感，适合视频与动态 */
        LIVELY,
        /** 正式规范：书面语、条理化连接词，适合通知与学术分享 */
        FORMAL;

        public static Style from(String raw) {
            if (raw == null) {
                return ELEGANT;
            }
            return switch (raw.trim().toLowerCase()) {
                case "concise" -> CONCISE;
                case "lively" -> LIVELY;
                case "formal" -> FORMAL;
                default -> ELEGANT;
            };
        }

        public String key() {
            return name().toLowerCase();
        }
    }

    /**
    * 一次优化请求。title / summary / content 任一可为空（只优化有内容的字段），
    * variant 用于「再优化一版」时在同等合适的表达间轮换选择（0 为首版）。
    */
    record Request(String title, String summary, String content, Style style, int variant) {
    }

    /**
    * 优化结果：各字段优化稿（入参为空的字段返回空串）、
    * 优化说明（做了哪些处理）、写作建议（开头/结尾等，仅建议不自动改）。
    */
    record Result(String title, String summary, String content,
    List<String> changes, List<String> suggestions, String provider) {
    }

    Result polish(Request request);
}
