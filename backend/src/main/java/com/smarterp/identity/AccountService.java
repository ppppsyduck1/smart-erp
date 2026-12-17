package com.smarterp.identity;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Service
public class AccountService implements ApplicationRunner {
    private final AccountMapper accounts;
    private final BCryptPasswordEncoder passwords;
    private final JwtEncoder encoder;
    private final String dummyHash;

    @Value("${erp.admin-password:}")
    private String initialPassword;

    public AccountService(AccountMapper accounts, BCryptPasswordEncoder passwords, JwtEncoder encoder) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.encoder = encoder;
        dummyHash = passwords.encode("unused");
    }

    @Override
    public void run(ApplicationArguments args) {
        if (find("admin") == null) {
            if (!valid(initialPassword))
                throw new IllegalStateException("首次启动请设置 ERP_ADMIN_PASSWORD，至少 12 个字符且不超过 72 字节");
            create("admin", initialPassword, "ADMIN");
        }
    }

    private Account find(String username) {
        return accounts.selectOne(new QueryWrapper<Account>().eq("username", username));
    }

    private boolean valid(String password) {
        return password != null && !password.isBlank() && password.length() >= 12
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public String login(String username, String password) {
        Account user = find(username);
        if (!valid(password) || !passwords.matches(password, user == null ? dummyHash : user.passwordHash) || user == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder().issuer("smart-erp").subject(user.id.toString())
                .issuedAt(now).expiresAt(now.plusSeconds(3600)).build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    public Account create(String username, String password, String role) {
        if (!valid(password))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码至少 12 个字符且不超过 72 字节");
        Account account = new Account();
        account.username = username;
        account.passwordHash = passwords.encode(password);
        account.roleCode = role;
        accounts.insert(account);
        return account;
    }

    public Account get(long id) {
        Account account = accounts.selectById(id);
        if (account == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "账号不存在");
        return account;
    }

    public List<Account> list() {
        return accounts.selectList(new QueryWrapper<Account>().select("id","username","role_code").orderByAsc("id"));
    }

    public void setRole(long id, String role) {
        Account account = get(id);
        if ("admin".equals(account.username))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "初始管理员角色不可修改");
        Account change = new Account();
        change.id = id;
        change.roleCode = role;
        accounts.updateById(change);
    }
}
