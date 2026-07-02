# enterprise-exhibition-system-backend

企业展会信息管理系统后端。

## 技术栈

- Spring Boot 3
- Java 17
- MyBatis-Plus
- MySQL 8
- Maven

## 当前已初始化

- 基础 SpringBoot 工程结构
- 通用返回体
- 企业管理模块骨架
- Mapper XML
- 数据库建表 SQL

## 启动前准备

1. 创建 MySQL 数据库，例如 `enterprise_exhibition_system`
2. 修改 `src/main/resources/application.yml` 中的数据库连接信息
3. 执行 `src/main/resources/sql/enterprise.sql`
4. 运行应用启动类

## 后续模块规划

- 展会管理
- 联系人管理
- 参展管理
- 收款管理
- 随行人员管理
- 数据分析
