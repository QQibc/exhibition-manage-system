-- 为现有展会分配场馆和展会类型
UPDATE exhibition SET venue_id = 8, type_id = 5 WHERE id = 1;  -- 东京机械展 -> 东京国际展览中心, 汽车电子
UPDATE exhibition SET venue_id = 7, type_id = 4 WHERE id = 2;  -- 汉诺威工业博览会 -> 法兰克福展览中心, 电驱系统
UPDATE exhibition SET venue_id = 6, type_id = 1 WHERE id = 3;  -- CES消费电子展 -> 慕尼黑展览中心, 智驾电子
UPDATE exhibition SET venue_id = 1, type_id = 1 WHERE id = 6;  -- 上海进出口博览会 -> 上海国家会展中心, 智驾电子
UPDATE exhibition SET venue_id = 2, type_id = 5 WHERE id = 7;  -- 广交会 -> 广州琶洲会展中心, 汽车电子
UPDATE exhibition SET venue_id = 3, type_id = 2 WHERE id = 8;  -- 高交会 -> 深圳国际会展中心, 低空飞行
UPDATE exhibition SET venue_id = 4, type_id = 3 WHERE id = 9;  -- 北京汽车展 -> 北京国际展览中心, 人形机器人
UPDATE exhibition SET venue_id = 5, type_id = 4 WHERE id = 10; -- 杭州电商博览会 -> 重庆国际博览中心, 电驱系统

-- 为已分配场馆的展会设置报名状态
UPDATE exhibition SET registration_status = 'OPEN' WHERE venue_id IS NOT NULL;

-- 为展会初始化展位数据（从booth表复制到exhibition_booth表）
INSERT INTO exhibition_booth (exhibition_id, booth_id, status, price)
SELECT e.id, b.id, 'AVAILABLE', b.base_price
FROM exhibition e
JOIN booth b ON b.venue_id = e.venue_id
WHERE e.venue_id IS NOT NULL
  AND e.deleted = 0
  AND b.deleted = 0
  AND NOT EXISTS (
    SELECT 1 FROM exhibition_booth eb
    WHERE eb.exhibition_id = e.id AND eb.booth_id = b.id
  );

-- 更新展会的展位总数和可用展位数
UPDATE exhibition e SET
  booth_count = (SELECT COUNT(*) FROM exhibition_booth eb WHERE eb.exhibition_id = e.id),
  available_booth_count = (SELECT COUNT(*) FROM exhibition_booth eb WHERE eb.exhibition_id = e.id AND eb.status = 'AVAILABLE')
WHERE e.venue_id IS NOT NULL AND e.deleted = 0;
