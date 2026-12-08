package ch.wisv.events.core.service.auth;

import ch.wisv.events.MockitoTest;
import ch.wisv.events.core.model.customer.Customer;
import ch.wisv.events.core.service.customer.CustomerService;

import java.time.Instant;
import java.util.*;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.Mock;

import static org.junit.Assert.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;

public class AuthenticationServiceImplTest extends MockitoTest {

    /** CustomerService. */
    @Mock
    private CustomerService customerService;

    /** CommitteeService: knows the committees BEHEER and W3CIE. */
    private final ch.wisv.events.core.service.committee.CommitteeService committeeService =
            new ch.wisv.events.core.service.committee.CommitteeServiceImpl(committeeRepository());

    /** AuthenticationService. */
    private AuthenticationServiceImpl authenticationService;

    private static ch.wisv.events.core.repository.CommitteeRepository committeeRepository() {
        ch.wisv.events.core.repository.CommitteeRepository repository =
                org.mockito.Mockito.mock(ch.wisv.events.core.repository.CommitteeRepository.class);
        org.mockito.Mockito.when(repository.findAllByOrderByDisplayNameAsc()).thenReturn(java.util.List.of(
                new ch.wisv.events.core.model.committee.Committee("BEHEER", "Beheer"),
                new ch.wisv.events.core.model.committee.Committee("W3CIE", "W3Cie")));
        return repository;
    }

    @Before
    public void setUp() {
        authenticationService = new AuthenticationServiceImpl(customerService, committeeService);
        authenticationService.setClaimName("google_groups");
    }

    @After
    public void tearDown() {
        authenticationService = null;
    }

    @Test
    public void testGetChUserInfoInvalidAuth() {
        Authentication auth = mock(UsernamePasswordAuthenticationToken.class);
        SecurityContextHolder.getContext().setAuthentication(auth);
        assertNull(authenticationService.getCurrentCustomer());
    }

    @Test
    public void testGetUserInfoInvalidUserInfo() {
        Authentication auth = mock(Authentication.class);
        HashMap<String, Object> claims = new HashMap<>();
        claims.put("sub", "WISVCH.1234");
        OidcUserInfo userInfo = new OidcUserInfo(claims);
        when(auth.getPrincipal()).thenReturn(new DefaultOidcUser(null,new OidcIdToken("11", Instant.MIN, Instant.MAX, claims), userInfo));

        SecurityContextHolder.getContext().setAuthentication(auth);
        assertNull(authenticationService.getCurrentCustomer());
    }

    @Test
    public void testGetCustomerByChUserInfoSub() throws Exception {
        Customer customer = new Customer();
        customer.setSub("WISVCH.1234");


        HashMap<String, Object> claims = new HashMap<>();
        claims.put("sub", "WISVCH.1234");
        claims.put("email", "email");
        claims.put("given_name", "name");
        claims.put("google_groups", new HashSet<>());
        OidcUserInfo userInfo = new OidcUserInfo(claims);

        OidcUserAuthority auth = mock(OidcUserAuthority.class);
        when(auth.getUserInfo()).thenReturn(userInfo);
        when(customerService.getBySub("WISVCH.1234")).thenReturn(customer);

        Authentication auth2 = mock(Authentication.class);
        when(auth2.getPrincipal()).thenReturn(new DefaultOidcUser(null,new OidcIdToken("11", Instant.MIN, Instant.MAX, claims), userInfo));

        SecurityContextHolder.getContext().setAuthentication(auth2);
        assertEquals(customer, authenticationService.getCurrentCustomer());
    }

    @Test
    public void testReplaceUserEmail() throws Exception {
        Customer customer = new Customer();
        customer.setSub("WISVCH.1234");
        customer.setEmail("notEmail");

        HashMap<String, Object> claims = new HashMap<>();
        claims.put("sub", "WISVCH.1234");
        claims.put("email", "email");
        claims.put("given_name", "name");
        claims.put("google_groups", new HashSet<>());
        OidcUserInfo userInfo = new OidcUserInfo(claims);

        Customer oneTimeOrderCustomer = new Customer();
        oneTimeOrderCustomer.setEmail("email");

        OidcUserAuthority auth = mock(OidcUserAuthority.class);
        when(auth.getUserInfo()).thenReturn(userInfo);
        when(customerService.getBySub("WISVCH.1234")).thenReturn(customer);
        when(customerService.getByEmail("email")).thenReturn(oneTimeOrderCustomer);

        Authentication auth2 = mock(Authentication.class);
        when(auth2.getPrincipal()).thenReturn(new DefaultOidcUser(null,new OidcIdToken("11", Instant.MIN, Instant.MAX, claims), userInfo));

        SecurityContextHolder.getContext().setAuthentication(auth2);
        assertEquals(customer, authenticationService.getCurrentCustomer());
        assertNotEquals("email", oneTimeOrderCustomer.getEmail());
        assertEquals("email", customer.getEmail());
    }

    @Test
    public void testGroupsBecomeCommittees() throws Exception {
        Customer customer = new Customer();
        customer.setSub("WISVCH.1234");

        HashMap<String, Object> claims = new HashMap<>();
        claims.put("sub", "WISVCH.1234");
        claims.put("email", "email");
        claims.put("given_name", "name");
        claims.put("google_groups", java.util.List.of("beheer", "W3Cie", "not-a-committee", "users"));
        OidcUserInfo userInfo = new OidcUserInfo(claims);
        when(customerService.getBySub("WISVCH.1234")).thenReturn(customer);

        Authentication auth = mock(Authentication.class);
        when(auth.getPrincipal()).thenReturn(new DefaultOidcUser(null, new OidcIdToken("11", Instant.MIN, Instant.MAX, claims), userInfo));
        SecurityContextHolder.getContext().setAuthentication(auth);

        assertEquals(customer, authenticationService.getCurrentCustomer());
        assertEquals(java.util.List.of("BEHEER", "W3CIE"), customer.getLdapGroups());
    }
}
