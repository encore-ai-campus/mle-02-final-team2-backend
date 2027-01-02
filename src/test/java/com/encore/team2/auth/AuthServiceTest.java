package com.encore.team2.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.encore.team2.auth.mapper.MemberMapper;
import com.encore.team2.auth.service.AuthService;
import com.encore.team2.auth.service.GoogleTokenVerifier;
import com.encore.team2.auth.service.GoogleUser;
import com.encore.team2.auth.service.Member;
import com.encore.team2.common.exception.ApiException;
import com.encore.team2.config.AdminProperties;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

/** 회원 조회·가입 흐름과 잘못된 구글 토큰 거부를 DB 없이 확인한다. */
class AuthServiceTest {

    private final MemberMapper mapper = mock(MemberMapper.class);
    private final AuthService service = new AuthService(mapper, new AdminProperties(List.of(" Admin@Example.com ")));
    private final GoogleUser user = new GoogleUser("sub-1", "a@example.com", "이름");
    private final Member member = new Member("20261231_000001", "a@example.com", "이름",
            Member.PENDING, Member.USER);

    @Test
    void existingMemberIsNotInsertedAgain() {
        when(mapper.updateLogin("sub-1", "a@example.com", "이름")).thenReturn(1);
        when(mapper.selectBySub("sub-1")).thenReturn(member);
        when(mapper.selectById(member.mbrId())).thenReturn(member);

        assertEquals(member, service.syncMember(user));
        verify(mapper, never()).insertMember(any(), any(), any(), any());
        verify(mapper, never()).selectNewMbrId();
    }

    @Test
    void unknownSubIsRegisteredWithNewId() {
        when(mapper.selectNewMbrId()).thenReturn("20261231_000001");
        when(mapper.selectBySub("sub-1")).thenReturn(member);
        when(mapper.selectById(member.mbrId())).thenReturn(member);

        assertEquals(member, service.syncMember(user));
        verify(mapper).insertMember("20261231_000001", "sub-1", "a@example.com", "이름");
    }

    @Test
    void configuredEmailBecomesAdminAndOthersDoNot() {
        GoogleUser admin = new GoogleUser("sub-2", "admin@example.com", "관리자");
        when(mapper.updateLogin("sub-2", "admin@example.com", "관리자")).thenReturn(1);
        when(mapper.selectBySub("sub-2")).thenReturn(member);
        service.syncMember(admin);
        verify(mapper).updateAdmin(member.mbrId());

        when(mapper.updateLogin("sub-1", "a@example.com", "이름")).thenReturn(1);
        when(mapper.selectBySub("sub-1")).thenReturn(member);
        service.syncMember(user);
        verify(mapper).updateNotAdmin(member.mbrId());
    }

    @Test
    void rolesAreWrittenAfterAdminSync() {
        when(mapper.updateLogin("sub-1", "a@example.com", "이름")).thenReturn(1);
        when(mapper.selectBySub("sub-1")).thenReturn(member);

        service.syncMember(user);

        InOrder order = inOrder(mapper);
        order.verify(mapper).updateNotAdmin(member.mbrId());
        order.verify(mapper).mergeRoles(member.mbrId());
        order.verify(mapper).selectById(member.mbrId());
    }

    @Test
    void malformedGoogleTokenIsUnauthorized() {
        ApiException e = assertThrows(ApiException.class,
                () -> new GoogleTokenVerifier("client-id").verify("not-a-token"));
        assertEquals(401, e.getStatus().value());
    }
}
