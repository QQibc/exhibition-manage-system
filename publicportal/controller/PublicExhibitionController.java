package com.enterprise.exhibition.publicportal.controller;

import com.enterprise.exhibition.common.result.ApiResult;
import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.publicportal.service.PublicExhibitionService;
import com.enterprise.exhibition.publicportal.vo.PublicExhibitionDetailVO;
import com.enterprise.exhibition.publicportal.vo.PublicExhibitionListVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公开门户 - 展会浏览接口
 *
 * <p>路由前缀 {@code /api/public/**} 已配置在 {@code WebConfig} 的 JWT 拦截白名单里，
 * 任何未登录访客都可调用。返回字段经 VO 严格脱敏，不含价格 / 库存 / 企业 / 内部备注。</p>
 *
 * <p>定位：双边市场的"消费侧"入口，吸引大众观众浏览 → 沉淀流量数据 → 反哺企业招商。</p>
 */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/public/exhibitions")
public class PublicExhibitionController {

    private final PublicExhibitionService publicExhibitionService;

    /**
     * 公开展会列表（分页）
     *
     * @param status   语义化状态：upcoming / ongoing / finished，不传则默认仅返回未结束的
     * @param typeId   展会类型 ID 筛选
     * @param keyword  关键词模糊匹配（name / location）
     * @param current  当前页（默认 1）
     * @param size     每页条数（默认 12，最大 50）
     */
    @GetMapping
    public ApiResult<PageResult<PublicExhibitionListVO>> page(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long typeId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "12") long size) {
        return ApiResult.success(publicExhibitionService.page(status, typeId, keyword, current, size));
    }

    /**
     * 公开展会详情
     *
     * <p>副作用：每次调用 {@code view_count + 1}，作为流量计数。</p>
     */
    @GetMapping("/{id}")
    public ApiResult<PublicExhibitionDetailVO> detail(@PathVariable Long id) {
        return ApiResult.success(publicExhibitionService.detail(id));
    }
}
