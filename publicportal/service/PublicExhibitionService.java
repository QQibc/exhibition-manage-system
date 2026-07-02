package com.enterprise.exhibition.publicportal.service;

import com.enterprise.exhibition.common.result.PageResult;
import com.enterprise.exhibition.publicportal.vo.PublicExhibitionDetailVO;
import com.enterprise.exhibition.publicportal.vo.PublicExhibitionListVO;
import com.enterprise.exhibition.publicportal.vo.PublicHomeVO;

/**
 * 公开门户 - 展会浏览服务
 *
 * 设计原则：
 *  - 与内部 ExhibitionService 物理隔离，避免内部接口加字段时把敏感信息泄露到公开接口
 *  - 返回 VO 严格脱敏，无价格 / 库存 / 企业 / 内部备注
 *  - 数据来源仍然是同一张 exhibition 表，只读，不写业务字段
 *  - 唯一的写操作：详情接口被访问时 view_count + 1（流量计数）
 */
public interface PublicExhibitionService {

    /**
     * 公开展会分页查询
     *
     * @param status   语义化状态：upcoming / ongoing / finished / null(全部活跃)
     *                 - upcoming  未开始
     *                 - ongoing   进行中
     *                 - finished  已结束
     *                 - null      默认仅返回未结束（upcoming + ongoing）
     * @param typeId   展会类型 ID（可选）
     * @param keyword  关键词（在 name / location 模糊匹配，可选）
     * @param current  当前页（1-based）
     * @param size     每页条数
     */
    PageResult<PublicExhibitionListVO> page(String status, Long typeId, String keyword,
                                            long current, long size);

    /**
     * 公开展会详情
     *
     * 副作用：调用一次 view_count += 1
     * 不做防刷（毕设场景不必），如果将来要加，可以在 Controller 层用 IP + 5min 滑动窗口去重
     *
     * @param id 展会 ID
     * @throws com.enterprise.exhibition.common.exception.BusinessException 展会不存在或已下架
     */
    PublicExhibitionDetailVO detail(Long id);

    /**
     * 营销首页聚合数据
     *
     * 一次返回首页所有需要的内容：
     *  - featured：精选热门展会（按 view_count 倒序，未结束的）
     *  - upcoming：即将开展（按 startTime 升序）
     *  - ongoing：正在进行（按 startTime 升序）
     *  - finished：历史回顾（按 actual_attendance 倒序）
     *  - stats：全站统计数据
     *  - types：展会类型列表（分类入口用）
     *
     * 单接口聚合而不是前端串行 5 个请求，降低首屏白屏时间
     */
    PublicHomeVO home();
}
