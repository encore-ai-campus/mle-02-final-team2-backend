package com.encore.team2.trade.service;

import tools.jackson.databind.JsonNode;

/**
 * 질문 작업의 상태와 결과. 어떤 LLM 을 썼는지 같은 내부 값은 담지 않는다.
 * 결과는 항목이 많고 AI 서버가 정하는 형식이라 그대로 전달한다.
 *
 * @since 2027. 01. 01
 */
public record TradeJobView(String jobId, String jobStatus, JsonNode progress, JsonNode result, JsonNode failure) {
}
