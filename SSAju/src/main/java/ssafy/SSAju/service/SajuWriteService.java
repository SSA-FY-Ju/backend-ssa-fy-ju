package ssafy.SSAju.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ssafy.SSAju.career.entity.Manse;
import ssafy.SSAju.career.entity.Saju;
import ssafy.SSAju.career.enums.AnalysisType;
import ssafy.SSAju.career.strategy.AnalysisOutcome;
import ssafy.SSAju.repository.SajuRepository;

/**
 * 완성된 분석 한 건을 새 {@code saju} 행으로 커밋한다.
 *
 * <p>외부 API 호출이 모두 끝난 뒤 짧은 트랜잭션 하나에서 INSERT만 한다. 같은 입력이어도 기존 행을
 * 찾거나 갱신·병합하지 않는다 — 요청마다 별도 결과가 남는 것이 이 기능의 계약이다. 이 메서드가
 * 정상 반환한 시점이 "성공한 분석"의 기준이며, 그 이후 응답 생성 실패는 쿼터 보상 대상이 아니다.
 */
@Service
@RequiredArgsConstructor
public class SajuWriteService {

    private final SajuRepository sajuRepository;

    @Transactional
    public Saju save(Long userId, AnalysisType analysisType, Manse manse, AnalysisOutcome outcome) {
        return sajuRepository.save(Saju.builder()
                .userId(userId)
                .analysisType(analysisType)
                .manse(manse)
                .inputJson(outcome.inputJson())
                .resultJson(outcome.resultJson())
                .build());
    }
}
