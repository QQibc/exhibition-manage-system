package com.enterprise.exhibition.publicportal.controller;

import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.publicportal.service.PublicExhibitionService;
import com.enterprise.exhibition.publicportal.vo.PublicHomeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公开门户 - 营销首页聚合接口
 *
 * <p>路径前缀 {@code /api/public/home} 已在 JWT 拦截白名单内，未登录访客可调。</p>
 *
 * <p>设计动机：首页要同时展示「精选 / 即将开展 / 进行中 / 历史回顾 / 统计 / 类型」六组数据，
 * 如果前端串行发 5-6 个请求，首屏白屏时间过长。聚合到一个接口里，一次响应即首屏可渲染。</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/home")
public class PublicHomeController {

    private final PublicExhibitionService publicExhibitionService;

    /**
     * 营销首页聚合数据
     *
     * 返回 PublicHomeVO，结构详见 VO 类注释
     */
    @GetMapping
    public ApiResult<PublicHomeVO> home() {
        return ApiResult.success(publicExhibitionService.home());
    }
}
