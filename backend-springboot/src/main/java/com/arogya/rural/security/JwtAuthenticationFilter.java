package com.arogya.rural.security;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
@Component @RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
        String path=request.getServletPath();
        if(path.equals("/api/auth/login") || path.equals("/api/auth/register") || path.startsWith("/api/auth/password-reset")) {chain.doFilter(request,response);return;}
        String header=request.getHeader("Authorization");
        if(header!=null && header.startsWith("Bearer ") && SecurityContextHolder.getContext().getAuthentication()==null) {
            String token=header.substring(7);
            if(!jwtService.isTokenValid(token)) {deny(response,401,"SESSION_EXPIRED","Your session has expired. Please log in again.");return;}
            UserPrincipal user;
            try {user=(UserPrincipal)userDetailsService.loadUserById(jwtService.extractUserId(token));
                if(!jwtService.matchesVersion(token,user.getTokenVersion())) {deny(response,401,"SESSION_EXPIRED","Your session has expired. Please log in again.");return;}
            } catch(UsernameNotFoundException | IllegalArgumentException e) {deny(response,401,"UNAUTHORIZED","Please log in again.");return;}
            if(!user.isEnabled()) {deny(response,403,"ACCOUNT_SUSPENDED","Account suspended. Contact the administrator.");return;}
            var auth=new UsernamePasswordAuthenticationToken(user,null,user.getAuthorities());auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));SecurityContextHolder.getContext().setAuthentication(auth);
        }
        chain.doFilter(request,response);
    }
    private void deny(HttpServletResponse response,int status,String code,String message) throws IOException {
        response.setStatus(status);response.setContentType("application/json");
        response.getWriter().write("{\"status\":"+status+",\"code\":\""+code+"\",\"message\":\""+message+"\"}");
    }
}
