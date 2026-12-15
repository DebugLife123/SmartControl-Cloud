package com.smartcontrol.cloud;

import io.swagger.v3.oas.models.*;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.*;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.*;

@Configuration
class ApiDocumentation {
    @Bean OpenAPI specification() {
        return new OpenAPI().info(new Info().title("智控云业务接口").version("1.0")
            .description("登录取得 token 后使用 Authorize。服务端按当前账号的车间过滤列表和详情。"))
            .components(new Components().addSecuritySchemes("JWT", new SecurityScheme()
                .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
            .addSecurityItem(new SecurityRequirement().addList("JWT"));
    }
    @Bean OpenApiCustomizer businessResponses() {
        return api -> api.getPaths().forEach((path,item) -> item.readOperationsMap().forEach((method,op) -> {
            var responses = op.getResponses();
            responses.addApiResponse("401", new ApiResponse().description("凭证缺失、无效或已过期"));
            if (path.equals("/api/auth/login")) { op.setSecurity(List.of()); return; }
            if (path.contains("{")) responses.addApiResponse("404",new ApiResponse().description("资源不存在或超出车间范围"));
            boolean command = op.getParameters()!=null && op.getParameters().stream().anyMatch(p -> "Idempotency-Key".equals(p.getName()));
            if (command || path.endsWith("/actions")) {
                responses.addApiResponse("403",new ApiResponse().description("角色或处理人不允许执行此操作"));
                responses.addApiResponse("409",new ApiResponse().description("版本、业务状态或请求内容冲突"));
                if (command) op.setDescription("Idempotency-Key 为 UUID。超时重试须复用同键和相同请求内容，同键不同内容返回 409。");
            }
        }));
    }
}
