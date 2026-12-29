package ssafy.SSAju.auth.adapter.inbound.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;

@Tag(name = "인증", description = "소셜 로그인")
interface AuthApi {

    @Operation(summary = "카카오 로그인", description = """
                    카카오 로그인 화면으로 이동한다. fetch가 아니라 브라우저의 페이지 이동으로 호출한다.

                    - 이미 가입한 회원이면 토큰을 쿠키에 담고 프론트 주소로 이동한다.
                    - 처음 온 사람이면 프론트의 `/signup`으로 이동한다.
                    - 실패하거나 취소하면 프론트의 `/login?error`로 이동한다.
                    """)
    @ApiResponse(responseCode = "302", description = "카카오 로그인으로 이동")
    ResponseEntity<Void> loginWithKakao();

    @Operation(summary = "회원 가입", description = """
                    처음 온 사람이 약관에 동의하면 호출한다. 쿠키를 함께 보내야 한다(`credentials: "include"`).

                    - 카카오 로그인 뒤 10분 안에 호출해야 한다.
                    - 두 약관 모두 `true`여야 한다.
                    - 가입하면 바로 로그인되고 토큰이 쿠키에 담긴다.
                    """)
    @ApiResponse(responseCode = "201", description = "가입 완료")
    @ApiResponse(responseCode = "400", description = "약관에 동의하지 않았거나 쿠키가 없음")
    @ApiResponse(responseCode = "401", description = "가입할 수 있는 시간이 지남")
    @ApiResponse(responseCode = "409", description = "이미 가입한 계정")
    ResponseEntity<Void> createAuth(
            @Parameter(hidden = true) String token,
            AuthCreateRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse);

    @Operation(summary = "토큰 재발급", description = """
                    액세스 토큰이 만료되어 401을 받으면 호출한다. 두 토큰이 모두 새것으로 바뀐다.

                    - 쿠키를 함께 보내야 한다(`credentials: "include"`).
                    - `XSRF-TOKEN` 쿠키의 값을 `X-XSRF-TOKEN` 헤더에 담아야 한다.
                    - 리프레시 토큰은 한 번만 쓸 수 있으므로 동시에 여러 번 호출하지 않는다.
                    """)
    @ApiResponse(responseCode = "204", description = "재발급 완료")
    @ApiResponse(responseCode = "400", description = "리프레시 토큰 쿠키가 없음")
    @ApiResponse(responseCode = "401", description = "리프레시 토큰이 만료됐거나 이미 사용됨")
    @ApiResponse(responseCode = "403", description = "CSRF 토큰이 없거나 다름")
    ResponseEntity<Void> refreshToken(
            @Parameter(hidden = true) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse);

    @Operation(summary = "로그아웃", description = """
                    리프레시 토큰을 지우고 토큰 쿠키를 비운다. 쿠키와 `X-XSRF-TOKEN` 헤더를 함께 보내야 한다.
                    """)
    @ApiResponse(responseCode = "204", description = "로그아웃 완료")
    @ApiResponse(responseCode = "403", description = "CSRF 토큰이 없거나 다름")
    ResponseEntity<Void> deleteToken(
            @Parameter(hidden = true) String refreshToken,
            HttpServletRequest httpRequest,
            HttpServletResponse httpResponse);
}
