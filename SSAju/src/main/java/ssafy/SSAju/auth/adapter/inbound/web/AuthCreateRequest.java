package ssafy.SSAju.auth.adapter.inbound.web;

import jakarta.validation.constraints.AssertTrue;

record AuthCreateRequest(
        @AssertTrue boolean termsAgreed, @AssertTrue boolean privacyAgreed) {}
