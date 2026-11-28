package ssafy.SSAju.dto.request;

import ssafy.SSAju.career.domain.BirthInfo;

/**
 * 분석 생성 요청의 공통 계약.
 *
 * <p>공통 실행 서비스는 요청에서 출생정보만 꺼내 쓰고, 유형별 나머지 필드는 해당 분석 전략만 해석한다.
 */
public sealed interface AnalysisRequest
        permits CareerTimingRequest, ConsultationRequest, CompatibilityRequest {

    BirthInfo birthInfo();
}
