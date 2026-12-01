# 集成验收与交付说明

高鸣远负责公共配置与组件、SQL 总稿、Git 集成、跨模块验收和部署。身份、分类、信息、审核认领及审计仍由相应组员负责；本说明不把已有业务实现改记为个人独立编写。

## 当前版本与验证依据

项目当前代码基线为 `17c11d5`。前端统一、权限对齐及实际检查范围见 [前端统一与项目复验](frontend-unification-2026-11-28.md) 与 [结构化结果](frontend-validation-2026-11-28.json)；此前综合修复的细节见 [综合修复记录](post-r4-validation-2026-11-22.md)。日期和测试层次分别保留，不将历史结果写成每次运行都重新执行。

原第四轮长篇报告、历史 PDF 及 11 月 8 日验收快照已移到项目外归档。原始 AI 使用与人工核查边界保留在 [开发过程](development-record.md)，个人实际校验仍以本人证据为准。

## 运行和验收

工程使用 JDK 11、传统 SSM、MySQL 和外部 Tomcat 9，以 WAR 交付；测试工具不进入运行包。部署配置见 [部署说明](deployment-r4.md)，新库初始化与旧库迁移见 [数据库升级](database-upgrade.md)。已有数据库不要用初始化脚本重置。

```powershell
./scripts/test-gmy-r4.ps1 -Port 8098
./scripts/package-gmy-r4.ps1 -VerificationPath '.local/本次验收目录/r4-verification.json'
```

验收使用带归属标记的专用数据库和单独容器，结束后清理。交接故障注入验证申请、物品、时间、版本及其他申请能共同回滚；旧库探针检查空九表升级、拒绝非空旧内容及部分结构、重复执行和原有授权保留。

打包工具检查源码指纹、WAR 哈希与清理记录，排除本机口令、缓存、日志、便携工具和 Git 内部数据。命令中的目录须替换为真实输出；通过自动验收不代表个人审阅或课堂答辩已经完成。

## 讲解入口

业务流程见 [需求分析](requirements.md) 和 [设计图](diagrams/README.md)；接口以 [当前约定](api-contracts-current.md) 和 [OpenAPI](openapi.json) 为准。实际交接与寻物找回的演示步骤见 [演示说明](gmy-r4-demo.md)。
