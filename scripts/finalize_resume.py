from pathlib import Path
from docx import Document
from docx.shared import Pt, RGBColor

src = Path(r'C:\Users\吴志鸿\Desktop\桌面文件夹\个人资料\吴志鸿4.0-泊巡智助优化版.docx')
out = Path(r'C:\Users\吴志鸿\Desktop\桌面文件夹\个人资料\吴志鸿4.0-后端AI应用方向-终稿初版.docx')
doc = Document(str(src))

def set_text(i, text, size=9, bold=False, color=(0x20,0x20,0x20), font='Arial'):
    p = doc.paragraphs[i]
    for r in list(p.runs):
        p._p.remove(r._r)
    r = p.add_run(text)
    r.font.name = font
    r.font.size = Pt(size)
    r.bold = bold
    r.font.color.rgb = RGBColor(*color)

# Education and skills: remove filler and make the technical profile scannable.
set_text(2, '电子与计算机工程专业 — GPA 3.48/4.0（前10%）| 核心课程均分85+')
set_text(3, '主修课程：数据结构、Java程序设计、Python、数据库原理、计算机网络、操作系统、软件工程')
set_text(10, 'CET-4合格证书 — 全国大学英语四级考试（516）')
set_text(12, 'Java后端：熟悉Java、面向对象设计与RESTful API；熟练使用Spring Boot、Spring MVC、MyBatis-Plus，能够独立完成领域建模、接口设计、参数校验、事务控制与异常处理。', size=8.6, font='微软雅黑')
set_text(13, '微服务与安全：熟悉Spring Cloud Alibaba、Nacos、Gateway、OpenFeign、Sentinel；掌握Spring Security + JWT认证、接口权限与数据范围控制。', size=8.6, font='微软雅黑')
set_text(14, '数据与缓存：熟练使用MySQL，理解索引、事务隔离、MVCC和行锁；熟悉Redis Hash/String/Set，能够设计缓存、限频、幂等、计数和会话方案。', size=8.6, font='微软雅黑')
set_text(15, '中间件与工程化：有RabbitMQ、Elasticsearch、Activiti7、WebSocket实践；熟悉Linux、Git、Maven、Docker、日志排障、接口联调、单元测试和运行验收。', size=8.6, font='微软雅黑')
set_text(16, 'Spring AI与RAG：具备Embedding、文本分块、ES索引、BM25+KNN混合召回、RRF融合、Prompt设计、SSE流式输出与引用溯源经验。', size=8.6, font='微软雅黑')
set_text(17, 'AI Agent：能够基于Spring AI设计路由、专业Agent、Supervisor编排、结构化上下文和结果审核；熟悉MCP工具发布/接入及人工确认式权限控制。', size=8.6, font='微软雅黑')
set_text(18, '前端与基础：能够使用Vue2、Element-UI完成管理端页面和接口联调；了解数据结构与算法、JVM、计算机网络及操作系统，具备完整交付实践。', size=8.6, font='微软雅黑')

# Internship: make responsibilities and evidence more direct.
set_text(21, '负责后端接口维护与联调，使用Apifox核对参数和返回数据，累计修复简单Bug 10+个。')
set_text(22, '完成用户权限、基础CRUD等功能开发，撰写/更新接口文档6篇，参与通用组件与单元测试建设。')
set_text(23, '参与日常代码Review和问题排查，跟进接口从开发到联调的交付闭环。')

# ParkOps project: four high-signal bullets, written as product capabilities.
set_text(28, '面向停车场运营方的一体化智能运营平台，覆盖车库、区域、车位、设备、传感器、订单、计费、告警和巡检审批；提供运营管理、设备诊断、知识问答与巡检协同能力。')
set_text(29, '运营与安全闭环：建立车库/区域/车位/设备/传感器关联模型，校验跨车库操作；支持告警异常合并、恢复、人工关闭和再次异常新建，结合行锁与唯一约束保证活动告警一致性；业务查询、巡检和推送统一执行车库范围授权。')
set_text(30, '实时监测与推送：接收设备心跳和传感器采样，保留故障状态并识别超时离线；使用一次性票据建立WebSocket连接，每次推送复核登录态、功能权限和车库授权，保障运营大屏实时、可控。')
set_text(31, '智能工作台与安全写入：基于Spring AI构建运营查询、设备诊断、知识检索和巡检Agent；Supervisor编排复合意图并传递有界证据，MCP Server提供7个只读工具，巡检工单采用“草稿-人工确认-Activiti审批”闭环，模型不直接写库。')
set_text(32, '交付验证：完成67张表初始化SQL、31项后端测试（含4项隔离MySQL测试）、前端生产构建及Core/MCP/Agent联调；验证工具发现、匿名拒绝、车库范围查询和SSE完成事件。')
set_text(33, '')

# 趣谷集: retain the strongest RAG/search evidence and compress implementation details.
set_text(35, '技术栈：Spring Cloud Alibaba · Nacos · Sentinel · OpenFeign · Gateway · JWT · Redis · Elasticsearch(IK+KNN) · RabbitMQ · MyBatis-Plus · MySQL · Quartz · LLM API', size=8.5, bold=True, color=(0x1e,0x3a,0x5f))
set_text(36, '')
set_text(37, '面向线下商场周边门店的线上聚合平台，采用Spring Cloud Alibaba构建10+微服务模块；主要参与RAG问答、全文检索、互动计数、发帖评论及通用组件建设。')
set_text(38, 'RAG问答：基于商品、评价与IP人设构建知识库，采用ES BM25+KNN双路召回与RRF融合排序，结合角色化Prompt实现SSE流式回答与引用溯源。')
set_text(39, '全文检索：基于Elasticsearch与IK分词支持筛选、高亮和相关性排序，RabbitMQ异步同步索引；发帖评论采用大字段分离、树形回复和跨服务批量缓存，降低列表查询与远程调用开销。')
set_text(40, '互动与通用能力：Redis Hash/String/Set实现计数、限频和去重，Quartz批量落库；使用策略模式支持本地/MinIO/OSS切换，统一Redis Key与TTL管理。')
set_text(41, '')
set_text(42, '')

# 云泊车海: remove duplicated legacy detail while keeping its award and core backend contribution.
set_text(47, '面向停车场运营方的车位管理与安全监测系统，整合红外、视觉识别及环境传感器数据，实现车位状态更新和安全监测；个人主要负责后端管理系统，持续迭代Activiti7工作流、Redis缓存和MyBatis-Plus持久层。')
set_text(48, '实时推送：以设备编码和API Key完成硬件鉴权，按传感器阈值分级告警，红外值映射车位状态并通过WebSocket推送前端大屏。')
set_text(49, '计费与流程：实现跨日分段计费、车位状态机和事务结算；集成Activiti7动态审批人、条件分支、BusinessKey关联和流程图高亮。')
set_text(50, '数据库：设计车位/车场/订单/传感器等15+张业务表，软删除统一管理，按车位类型匹配计费规则并以通用规则兜底，Redis缓存加速查询。')
set_text(51, '')

# The summary repeats evidence already present and was causing an orphaned third page.
set_text(52, '')
set_text(53, '')
set_text(54, '')
set_text(55, '')

doc.save(str(out))
print(out)
