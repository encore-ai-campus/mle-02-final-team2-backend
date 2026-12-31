package com.encore.team2.trade.service;

/**
 * 접수한 질문 작업.
 *
 * @param jobStatus QUEUED, RUNNING, DONE, FAILED
 * @since 2027. 01. 01
 */
public record TradeJobAccepted(String jobId, String jobStatus) {
}
