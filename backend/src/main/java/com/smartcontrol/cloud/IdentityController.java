package com.smartcontrol.cloud;

import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import com.smartcontrol.cloud.production.OrganizationScope;

@RestController
@RequestMapping("/api")
class IdentityController {
    record Login(String username, String password) {}
    record Session(String token) {}
    record Profile(String username, String displayName, List<String> roles, List<CatalogMapper.Workshop> workshops, List<CatalogMapper.Team> teams) {}
    private final CatalogMapper catalog; private final PasswordEncoder passwords; private final Tokens tokens; private final OrganizationScope scope;
    private final String dummyHash;
    IdentityController(CatalogMapper catalog, PasswordEncoder passwords, Tokens tokens, OrganizationScope scope) { this.catalog=catalog;this.passwords=passwords;this.tokens=tokens;this.scope=scope;this.dummyHash=passwords.encode(java.util.UUID.randomUUID().toString()); }
    @PostMapping("/auth/login") Session login(@RequestBody Login input) {
        var account=catalog.account(input.username());
        if (input.password()==null || !passwords.matches(input.password(),account==null?dummyHash:account.passwordHash()) || account==null || !account.enabled()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return new Session(tokens.issue(account.username()));
    }
    @GetMapping("/me") Profile me(Principal principal) {
        String username=principal.getName(); var account=catalog.account(username);
        if(account==null || !account.enabled()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return new Profile(username,account.displayName(),catalog.roles(username),catalog.workshops(username),catalog.teams(username));
    }
}
