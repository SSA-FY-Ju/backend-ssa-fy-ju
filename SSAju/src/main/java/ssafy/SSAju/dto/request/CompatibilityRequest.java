package ssafy.SSAju.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import ssafy.SSAju.career.domain.BirthInfo;
import ssafy.SSAju.career.util.AnalysisConstants;
import ssafy.SSAju.career.util.JobCategoryEnum;

import java.time.LocalDate;
import java.time.LocalTime;

public record CompatibilityRequest(
        @NotNull LocalDate userBirthDate,
        LocalTime userBirthTime,
        @NotNull @Valid TargetRoleRequest targetRole,
        @NotBlank String companyName,
        LocalDate companyFoundingDate,
        LocalTime companyFoundingTime
) implements AnalysisRequest {

    /** 사용자 출생 시각이 없으면 기본 시각으로 분석한다. */
    @Override
    public BirthInfo birthInfo() {
        LocalTime birthTime = userBirthTime != null ? userBirthTime : AnalysisConstants.DEFAULT_BIRTH_TIME;
        return new BirthInfo(userBirthDate, birthTime);
    }

    public record TargetRoleRequest(
            @NotNull JobCategoryEnum category,
            String detailName
    ) {}
}
