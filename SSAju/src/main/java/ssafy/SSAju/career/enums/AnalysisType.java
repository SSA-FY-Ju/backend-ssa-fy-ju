package ssafy.SSAju.career.enums;

/**
 * 분석 유형. {@code consumesDailyQuota}는 이 유형 요청이 공유 일일 쿼터를 1회 차감하는지 여부다
 * (관운은 차감하지 않고 컨설팅·궁합은 같은 한도를 공유한다).
 */
public enum AnalysisType {
    SAJU(false),
    CAREER_CONSULTATION(true),
    COMPANY_COMPATIBILITY(true);

    private final boolean consumesDailyQuota;

    AnalysisType(boolean consumesDailyQuota) {
        this.consumesDailyQuota = consumesDailyQuota;
    }

    public boolean consumesDailyQuota() {
        return consumesDailyQuota;
    }
}
