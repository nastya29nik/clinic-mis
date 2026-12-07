package com.clinic.mis.config;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class EmployeeUserDetailsService implements UserDetailsService {

    private final JdbcTemplate jdbcTemplate;

    public EmployeeUserDetailsService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return jdbcTemplate.query(
                "SELECT login, password_hash, role, is_active FROM employees WHERE login = ?",
                rs -> {
                    if (!rs.next()) {
                        throw new UsernameNotFoundException("Employee not found: " + username);
                    }
                    return User.withUsername(rs.getString("login"))
                            .password(rs.getString("password_hash"))
                            .roles(rs.getString("role"))
                            .disabled(!rs.getBoolean("is_active"))
                            .build();
                },
                username
        );
    }
}
