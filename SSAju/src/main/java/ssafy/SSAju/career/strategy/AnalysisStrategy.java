package ssafy.SSAju.career.strategy;

import ssafy.SSAju.career.domain.AnalysisTimeContext;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.dto.request.AnalysisRequest;

/**
 * 분석 유형 하나의 계산을 맡는 전략.
 *
 * <p>공통 실행 서비스는 인증·쿼터·프로필/만세력 확보·저장을 맡고, 전략은 유형별 계산 전체를 맡는다.
 * 유형별 요청 필드 해석, 외부 조회, 점수 계산, 필요하면 프롬프트 조립과 OpenAI 호출, 결과 검증까지
 * 전략 안에서 끝낸다.
 */
public interface AnalysisStrategy {

    boolean supports(AnalysisType type);

    /**
     * 이번 요청의 분석을 수행하고 저장할 입력·검증된 결과 JSON을 돌려준다.
     *
     * <p>시간 문맥은 요청 시작 시점에 확정된 값이며 전략은 현재 시각을 다시 읽지 않는다.
     */
    AnalysisOutcome analyze(AnalysisRequest request, Manse manse, AnalysisTimeContext time);
}
