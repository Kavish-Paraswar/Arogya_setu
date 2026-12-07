package com.arogya.rural.security;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.filter.OncePerRequestFilter;
import java.util.concurrent.ConcurrentHashMap;
import java.io.IOException;
/** Single-instance protection. Deliberately ignores untrusted forwarded IP headers. */
@Component @Order(1)
public class AuthRateLimitFilter extends OncePerRequestFilter {
    private record Window(long starts,int count) {}
    private final ConcurrentHashMap<String,Window> attempts=new ConcurrentHashMap<>();
    @Value("${app.auth.rate-limit:30}") private int limit;
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws IOException,ServletException {
        if(!"POST".equals(req.getMethod()) || !req.getServletPath().startsWith("/api/auth/")) {chain.doFilter(req,res);return;}
        long now=System.currentTimeMillis();
        attempts.entrySet().removeIf(e->now-e.getValue().starts()>60000);
        if(attempts.size()>10000 && !attempts.containsKey(req.getRemoteAddr())) {deny(res);return;}
        Window window=attempts.compute(req.getRemoteAddr(),(key,old)->old==null || now-old.starts()>60000?new Window(now,1):new Window(old.starts(),old.count()+1));
        if(window.count()>limit) {deny(res);return;}chain.doFilter(req,res);
    }
    private void deny(HttpServletResponse res)throws IOException {res.setStatus(429);res.setHeader("Retry-After","60");res.setContentType("application/json");res.getWriter().write("{\"status\":429,\"code\":\"RATE_LIMITED\",\"message\":\"Too many attempts. Please wait one minute.\"}");}
}
