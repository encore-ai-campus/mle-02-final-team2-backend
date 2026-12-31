package com.encore.team2.trade.service;

import java.util.List;
import java.util.Map;

/**
 * 품목분류 질문 접수 값. AI 서버의 요청 형식과 같다.
 *
 * @param question      질문. 되묻기에 답할 때는 사용자의 답
 * @param previousJobId 되묻기에 답할 때 앞 작업 ID
 * @param facts         고른 물품 사실 문장
 * @param selectedCodes 물품 ID 별로 고른 번호 (previousJobId 필요)
 * @since 2027. 01. 01
 */
public record TradeJobRequest(String question, String previousJobId, List<String> facts,
        Map<String, String> selectedCodes) {

    private static final int MAX_QUESTION = 2000;
    private static final int MAX_FACTS = 20;
    private static final int MAX_SELECTED = 10;

    public TradeJobRequest {
        question = question == null ? "" : question;
        facts = facts == null ? List.of() : facts;
        selectedCodes = selectedCodes == null ? Map.of() : selectedCodes;
    }

    /** AI 서버가 거절할 값은 보내기 전에 걸러 낸다. */
    public boolean isValid() {
        boolean hasSelection = !selectedCodes.isEmpty();
        return question.length() <= MAX_QUESTION && facts.size() <= MAX_FACTS && selectedCodes.size() <= MAX_SELECTED
                && (!question.isBlank() || hasSelection)
                && (!hasSelection || previousJobId != null);
    }
}
