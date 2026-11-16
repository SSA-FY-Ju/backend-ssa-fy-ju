package ssafy.SSAju.career.provider;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ssafy.SSAju.career.entity.UserProfile;
import ssafy.SSAju.repository.UserProfileRepository;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 출생정보(생년월일·시각)에 해당하는 공유 프로필을 조회하거나 최초 1회 생성한다.
 *
 * <p>중복 생성은 (birthDate, birthTime) 유일 제약이 막는다.
 *
 * <p>프로필의 출생정보는 생성 후 변경하지 않는다 — 여러 사용자와 과거 분석이 이 행을 공유한다.
 */
@Component
@RequiredArgsConstructor
public class UserProfileProvider {

    private final UserProfileRepository userProfileRepository;

    public UserProfile findOrCreate(LocalDate birthDate, LocalTime birthTime) {
        return userProfileRepository.findByBirthDateAndBirthTime(birthDate, birthTime)
                .orElseGet(() -> userProfileRepository.save(UserProfile.builder()
                        .birthDate(birthDate)
                        .birthTime(birthTime)
                        .build()));
    }
}
