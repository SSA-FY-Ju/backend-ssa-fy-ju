package ssafy.SSAju.career.strategy;

/**
 * 분석 전략 한 번의 실행 결과. 새 {@code saju} 행의 두 JSON 컬럼에 그대로 저장된다.
 *
 * <p>입력도 전략이 만든다 — 기업 궁합의 실제 회사 설립일·취득 경로처럼 계산 도중에야 확정되는
 * 값은 전략만 알기 때문이다. 공통 실행 서비스는 두 문자열을 해석하지 않고 저장만 한다.
 *
 * @param inputJson  요청값과 실제 계산에 사용한 값(분석 기준 연·월 포함)
 * @param resultJson 분석 ID를 제외한 완성 결과
 */
public record AnalysisOutcome(String inputJson, String resultJson) {
}
