package ssafy.SSAju.career.domain;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 분석에 사용할 출생정보(생년월일·시각). 공통 실행 서비스가 이 값으로 프로필과 만세력을 확보한다.
 */
public record BirthInfo(LocalDate birthDate, LocalTime birthTime) {
}
