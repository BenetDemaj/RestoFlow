package com.pulse.shared.security;

import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return CurrentUser.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter,
                                  ModelAndViewContainer mav,
                                  NativeWebRequest request,
                                  WebDataBinderFactory binderFactory) {

        Object principal = SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();

        if (!(principal instanceof Jwt jwt)) {
            throw new IllegalStateException("Kërkesa nuk ka token të vlefshëm");
        }

        List<String> roles = jwt.getClaimAsStringList("roles");
        List<String> locations = jwt.getClaimAsStringList("locations");

        return new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                UUID.fromString(jwt.getClaimAsString("tenant")),
                jwt.getClaimAsString("name"),
                roles == null ? Set.of() : Set.copyOf(roles),
                locations == null
                        ? Set.of()
                        : locations.stream().map(UUID::fromString).collect(Collectors.toSet())
        );
    }
}