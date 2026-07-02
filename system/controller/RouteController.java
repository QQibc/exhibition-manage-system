package com.enterprise.exhibition.system.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 动态路由控制器
 */
@RestController
public class RouteController {

    /**
     * 获取动态路由
     */
    @GetMapping("/get-async-routes")
    public Map<String, Object> getAsyncRoutes() {
        List<Map<String, Object>> routes = new ArrayList<>();
        
        // 系统管理路由
        Map<String, Object> systemRoute = new HashMap<>();
        systemRoute.put("path", "/system");
        systemRoute.put("redirect", "/system/user/index");
        
        Map<String, Object> systemMeta = new HashMap<>();
        systemMeta.put("icon", "ri:settings-3-line");
        systemMeta.put("title", "系统管理");
        systemMeta.put("rank", 9);
        systemRoute.put("meta", systemMeta);
        
        List<Map<String, Object>> systemChildren = new ArrayList<>();
        
        // 用户管理
        Map<String, Object> userRoute = new HashMap<>();
        userRoute.put("path", "/system/user/index");
        userRoute.put("name", "SystemUser");
        userRoute.put("component", "system/user/index");
        Map<String, Object> userMeta = new HashMap<>();
        userMeta.put("title", "用户管理");
        userRoute.put("meta", userMeta);
        systemChildren.add(userRoute);
        
        // 角色管理
        Map<String, Object> roleRoute = new HashMap<>();
        roleRoute.put("path", "/system/role/index");
        roleRoute.put("name", "SystemRole");
        roleRoute.put("component", "system/role/index");
        Map<String, Object> roleMeta = new HashMap<>();
        roleMeta.put("title", "角色管理");
        roleRoute.put("meta", roleMeta);
        systemChildren.add(roleRoute);
        
        // 菜单管理
        Map<String, Object> menuRoute = new HashMap<>();
        menuRoute.put("path", "/system/menu/index");
        menuRoute.put("name", "SystemMenu");
        menuRoute.put("component", "system/menu/index");
        Map<String, Object> menuMeta = new HashMap<>();
        menuMeta.put("title", "菜单管理");
        menuRoute.put("meta", menuMeta);
        systemChildren.add(menuRoute);
        
        // 部门管理
        Map<String, Object> deptRoute = new HashMap<>();
        deptRoute.put("path", "/system/dept/index");
        deptRoute.put("name", "SystemDept");
        deptRoute.put("component", "system/dept/index");
        Map<String, Object> deptMeta = new HashMap<>();
        deptMeta.put("title", "部门管理");
        deptRoute.put("meta", deptMeta);
        systemChildren.add(deptRoute);
        
        systemRoute.put("children", systemChildren);
        routes.add(systemRoute);
        
        Map<String, Object> result = new HashMap<>();
        result.put("code", 0);
        result.put("message", "操作成功");
        result.put("data", routes);
        return result;
    }
}
