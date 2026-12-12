package com.educore.sge.auth;

import jakarta.servlet.http.*;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;

@Component
public class InstitutionAudit implements WebMvcConfigurer, HandlerInterceptor {
    private final JdbcTemplate jdbc;
    public InstitutionAudit(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/v1/**")
                .excludePathPatterns("/api/v1/auth/**","/api/v1/public/**");
    }
    @Override
    public void afterCompletion(HttpServletRequest req,HttpServletResponse res,Object handler,Exception ex) {
        if (ex!=null || res.getStatus()/100!=2 || !java.util.Set.of("POST","PUT","PATCH","DELETE").contains(req.getMethod())) return;
        var actor=SecurityContextHolder.getContext().getAuthentication();
        if(actor==null || !(actor.getDetails() instanceof SessionAuthFilter.SessionIdentity id)) return;
        Object route=req.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if(route==null) return;
        Object params=req.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        Object target=null;
        if(params instanceof Map<?,?> map) {
            for(String key:java.util.List.of("id","post","studentId","staffId","room")) {
                if(map.get(key)!=null){target=map.get(key);break;}
            }
        }
        jdbc.update("""
            INSERT INTO institutional_audit(tenant_id,actor_id,actor_role,operation,route,entity_id)
            VALUES(?,?,?,?,?,?)
            """,id.tenantId(),id.accountId(),actor.getAuthorities().iterator().next().getAuthority().replace("ROLE_",""),
            req.getMethod(),route.toString(),target);
    }
}
