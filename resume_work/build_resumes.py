from docx import Document
from docx.shared import Inches, Pt, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT, WD_CELL_VERTICAL_ALIGNMENT
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.enum.section import WD_SECTION
from pathlib import Path

OUT = Path(r'C:\Users\吴志鸿\Desktop\桌面文件夹\个人资料')
PHOTO = Path(r'C:\Users\吴志鸿\Desktop\resume_work\unz\word\media\image4.jpeg')
BLUE='1F4E79'; LIGHT='EAF2FB'; GRAY='F4F6F8'; DARK='172B4D'

def shade(cell, fill):
    tcPr=cell._tc.get_or_add_tcPr(); shd=tcPr.find(qn('w:shd'))
    if shd is None: shd=OxmlElement('w:shd'); tcPr.append(shd)
    shd.set(qn('w:fill'), fill)
def set_cell_margins(cell, top=70, start=100, bottom=70, end=100):
    tc=cell._tc; tcPr=tc.get_or_add_tcPr(); m=tcPr.first_child_found_in('w:tcMar')
    if m is None: m=OxmlElement('w:tcMar'); tcPr.append(m)
    for side,val in [('top',top),('start',start),('bottom',bottom),('end',end)]:
        node=m.find(qn('w:'+side))
        if node is None: node=OxmlElement('w:'+side); m.append(node)
        node.set(qn('w:w'),str(val)); node.set(qn('w:type'),'dxa')
def set_run(run, size=10.5, bold=False, color='222222', font='Microsoft YaHei'):
    run.font.name=font; run._element.rPr.rFonts.set(qn('w:eastAsia'),font)
    run.font.size=Pt(size); run.bold=bold; run.font.color.rgb=RGBColor.from_string(color)
def add_text(p, text, bold=False, size=10.5, color='222222'):
    r=p.add_run(text); set_run(r,size,bold,color); return r
def para(doc, text='', size=10.5, space_after=2, line=1.05, left=0, first=0, bold=False):
    p=doc.add_paragraph(); p.paragraph_format.space_after=Pt(space_after); p.paragraph_format.line_spacing=line
    p.paragraph_format.left_indent=Inches(left); p.paragraph_format.first_line_indent=Inches(first)
    add_text(p,text,size=size,bold=bold); return p
def heading(doc, text):
    p=doc.add_paragraph(); p.paragraph_format.space_before=Pt(6); p.paragraph_format.space_after=Pt(3)
    add_text(p,text,bold=True,size=14,color=BLUE)
    pPr=p._p.get_or_add_pPr(); borders=OxmlElement('w:pBdr'); bottom=OxmlElement('w:bottom'); bottom.set(qn('w:val'),'single'); bottom.set(qn('w:sz'),'4'); bottom.set(qn('w:space'),'2'); bottom.set(qn('w:color'),'D9E2F0'); borders.append(bottom); pPr.append(borders)
    return p
def bullet(doc, lead, body, level=0, size=10.2):
    p=doc.add_paragraph(style=None); p.style=doc.styles['Normal']; p.paragraph_format.left_indent=Inches(0.16+0.18*level); p.paragraph_format.first_line_indent=Inches(-0.12); p.paragraph_format.space_after=Pt(2); p.paragraph_format.line_spacing=1.04
    add_text(p,'• ',size=size); add_text(p,lead,bold=True,size=size); add_text(p,body,size=size); return p
def project(doc, name, date, stack, intro, bullets):
    p=doc.add_paragraph(); p.paragraph_format.space_before=Pt(5); p.paragraph_format.space_after=Pt(1)
    add_text(p,name,bold=True,size=12.2,color='111111'); add_text(p,'    '+date,bold=True,size=10.5,color=BLUE)
    p=doc.add_paragraph(); p.paragraph_format.space_after=Pt(2); p.paragraph_format.line_spacing=1.0
    add_text(p,'技术栈：',bold=True,size=9.8,color=BLUE); add_text(p,stack,size=9.8,color=BLUE)
    para(doc,intro,size=10.2,space_after=2,line=1.04)
    for lead,body in bullets: bullet(doc,lead,body)
def setup(doc):
    sec=doc.sections[0]; sec.top_margin=Inches(.38); sec.bottom_margin=Inches(.38); sec.left_margin=Inches(.58); sec.right_margin=Inches(.58)
    st=doc.styles['Normal']; st.font.name='Microsoft YaHei'; st._element.rPr.rFonts.set(qn('w:eastAsia'),'Microsoft YaHei'); st.font.size=Pt(10.5); st.font.color.rgb=RGBColor(34,34,34)
def header(doc, title):
    t=doc.add_table(rows=1, cols=2); t.alignment=WD_TABLE_ALIGNMENT.CENTER; t.autofit=False; t.columns[0].width=Inches(6.15); t.columns[1].width=Inches(1.0)
    c=t.cell(0,0); shade(c,LIGHT); set_cell_margins(c,140,180,140,180); c.vertical_alignment=WD_CELL_VERTICAL_ALIGNMENT.CENTER
    p=c.paragraphs[0]; p.paragraph_format.space_after=Pt(2); add_text(p,'吴志鸿',bold=True,size=22,color=DARK)
    p=c.add_paragraph(); p.paragraph_format.space_after=Pt(3); add_text(p,title,bold=True,size=13,color='2867D7')
    p=c.add_paragraph(); p.paragraph_format.space_after=Pt(1); add_text(p,'沈阳工业大学 电子与计算机工程 | 2023.09 - 2027.06 | GPA 3.48/4.0（前10%）',size=9.7,color=DARK)
    p=c.add_paragraph(); p.paragraph_format.space_after=Pt(1); add_text(p,'手机：18586746339  |  邮箱：wzhy123zz@163.com',size=9.7,color=DARK)
    p=c.add_paragraph(); p.paragraph_format.space_after=Pt(0); add_text(p,'GitHub：github.com/SpArkle-WU  |  年龄：22岁  |  可随时到岗',size=9.7,color=DARK)
    c=t.cell(0,1); shade(c,LIGHT); set_cell_margins(c,80,80,80,80); p=c.paragraphs[0]; p.alignment=WD_ALIGN_PARAGRAPH.CENTER; p.add_run().add_picture(str(PHOTO),width=Inches(.82))
    doc.add_paragraph().paragraph_format.space_after=Pt(0)
def education(doc):
    heading(doc,'教育背景'); para(doc,'主修课程：数据结构、Java程序设计、Python、数据库原理、计算机组成原理、计算机网络、操作系统、Linux、软件工程',size=10.1,space_after=2)
def save(doc,name):
    p=OUT/name; doc.save(p); return p

def build(kind):
    d=Document(); setup(d)
    titles={'综合版':'后端开发工程师（AI 应用方向）· 2027 届','backend':'Java 后端开发工程师 · 2027 届','agent':'Java 后端 / AI Agent 应用开发 · 2027 届'}
    header(d,titles[kind]); education(d)
    if kind=='backend':
        heading(d,'实习经历'); para(d,'亚信科技（中国）沈阳分公司  —  后端开发实习  |  2026.03 - 2026.06',size=11,bold=False)
        bullet(d,'接口维护与联调：','使用 Apifox 核对接口参数和返回数据，定位并修复接口缺陷 10+ 个，累计维护核心接口 20+ 个。')
        bullet(d,'模块开发：','熟悉企业项目分层架构与业务逻辑，独立完成用户权限、基础数据管理等 4 个模块共 15+ 个接口，补充接口文档。')
        bullet(d,'工程协作：','参与通用组件建设与单元测试编写，坚持每日代码 Review，形成规范的编码与协作习惯。')
        heading(d,'项目经历')
        project(d,'云泊车海  —  多维传感智慧停车场系统','2025.04 - 2025.09','Spring Boot · MyBatis-Plus · MySQL · Redis · Activiti7 · Spring Security + JWT · Vue2 · WebSocket · Quartz','面向停车场运营方的车位管理与安全监测系统，团队基于 RuoYi 搭建，整合红外、视觉识别及环境传感器数据。本人负责后端核心模块。',[('实时推送：','设计 API Key 鉴权和四级告警，按传感器类型与阈值判定状态，通过 WebSocket 广播并支持断线重连。'),('计费结算：','实现按自然日分段、按时费率、夜间优惠和封顶规则，结算结果经缓存与数据库校验保持一致。'),('流程集成：','使用 Activiti7 实现巡检审批流，支持 UEL 动态审批人、多级分支、BusinessKey 关联和流程图实时高亮。'),('数据库设计：','统一车位、车场、订单、传感器等核心业务表管理，结合 MyBatis-Plus 消除重复 SQL，高频查询使用 Redis 加速。')])
        project(d,'趣合集  —  二次元周边内容与交易平台','2026.03 - 2026.06','Spring Cloud Alibaba · Nacos · Sentinel · OpenFeign · Gateway · Redis · Elasticsearch · MySQL · RabbitMQ · Quartz','面向本地生活和二次元周边内容的微服务平台，团队协作推进，本人主要负责检索、互动和通用组件。',[('全文检索：','基于 Elasticsearch + IK 支持价格区间、发布时间等 range 筛选、关键词高亮与相关性排序，RabbitMQ 异步同步索引。'),('评论与互动：','采用大字段分离、树形回复、跨服务缓存和 Redis Hash/String/Set，实现评论分页、点赞限频、收藏去重。'),('通用能力：','通过策略模式和 @ConditionalOnProperty 实现本地、MinIO、OSS 文件存储切换，统一 Redis Key 前缀与 TTL 管理。')])
        project(d,'沧巡智助  —  智慧停车运营与 AI Agent 平台','2026.07 - 至今','Java 17 · Spring Boot 3 · Spring AI · Elasticsearch · MCP · SSE · JWT · 原业务 Java 8 / Spring Boot 2','在已有智慧停车业务系统之上建设独立 Agent 服务，兼顾业务系统稳定性与模型能力边界。',[('Agent 编排：','实现 RouteAgent + Supervisor 意图路由和串行调度，使用 Prompt 约束结构化 JSON 输出，支持未知枚举回退、围栏剥离和超限澄清。'),('服务边界：','通过只读工具白名单、JWT 权限透传、ToolContext 服务端复核和证据上下文界断，限制模型越权访问并避免提示注入污染。'),('工程落地：','实现 SSE status/content/done/error 流式事件、LOCAL/MCP 双模式 Tool Calling、超时重试和错误收敛，建设固定用例评测中心。')])
        heading(d,'技术能力'); para(d,'Java 后端：Java、Spring Boot、Spring MVC、MyBatis-Plus、RESTful API、参数校验、事务与异常处理；',size=10.1)
        para(d,'微服务与工程：Spring Cloud Alibaba、Nacos、Gateway、OpenFeign、Sentinel、Spring Security + JWT、Linux、Git、Maven、Docker；',size=10.1)
        para(d,'数据与中间件：MySQL（索引、事务隔离、MVCC、锁）、Redis（缓存、限频、计数、会话）、RabbitMQ、Elasticsearch、Activiti7、WebSocket；',size=10.1)
        para(d,'AI 应用基础：了解 Spring AI、RAG、Embedding、BM25/KNN 混合检索、Prompt 设计、SSE 流式输出及 MCP 工具调用，可将 AI 能力接入业务服务。',size=10.1)
        heading(d,'证书与荣誉'); para(d,'《JAVA 程序员》职业技术证书（初级）；第十六届蓝桥杯省级三等奖（2025）；第十七届中国大学生计算机设计大赛省级二等奖（2024）；校级奖学金四次；CET-4（516）。',size=10.1)
    elif kind=='agent':
        heading(d,'核心项目'); project(d,'沧巡智助  —  智慧停车运营与 AI Agent 平台','2026.07 - 至今','Java 17 · Spring Boot 3 · Spring AI · Elasticsearch · MCP · SSE · JWT · 原业务 Java 8 / Spring Boot 2','在智慧停车系统之上新增独立 Agent 服务层，以自然语言提供运营查询、设备诊断、知识问答与巡检协同。本人负责 Agent 编排、流式对话、Tool Calling 及评测中心。',[('多 Agent 编排：','设计 RouteAgent + Supervisor，使用 Prompt 约束 LLM 输出结构化 JSON 意图；支持围栏剥离、未知枚举回退和意图超限澄清，串行调度运营查询、设备诊断、知识检索、巡检四类专业 Agent。'),('证据上下文：','中间结果标记为“证据线索”并设置界断，避免下文污染与提示注入；模型仅访问只读工具白名单，业务数据收敛在原系统权限范围内。'),('流式对话：','以 SSE status/content/done/error 四类事件分阶段推送 Agent 状态和耗时，前端可按 Agent 类型展示步骤进度，支持超时、重试和错误收敛。'),('Tool Calling：','实现 LOCAL/MCP 双模式切换，使用 JWT + ToolContext 透传用户身份并在服务端复核，修复 MCP 转换导致的请求元数据丢失问题。'),('受控写入：','采用 AI 草稿 + 人工确认 + 分布式锁 + 结果缓存 + 业务唯一约束，确保重复确认与网络重试不产生重复工单，写权限始终由人工确认控制。'),('评测中心：','沉淀覆盖运营查询、设备诊断、巡检协同、知识问答和安全边界的固定用例，支持批量执行与自动评分；当前 14 条用例全部通过，路由、内容、安全三项通过率均为 100%，平均耗时 10.4 秒。')])
        project(d,'趣合集  —  二次元周边内容与交易平台','2026.03 - 2026.06','Spring Cloud Alibaba · Elasticsearch（IK + BM25/KNN）· Redis · RabbitMQ · LLM API（DeepSeek）','面向本地生活和二次元周边内容的微服务平台，本人负责 RAG 问答、全文检索、互动计数与通用组件。',[('RAG 问答：','将商品、评价和 IP 人设等多源内容构建统一向量知识库，使用 ES BM25 + KNN 双路召回与 RRF 融合，结合角色化 Prompt 输出带引用的回答。'),('全文检索：','基于 Elasticsearch + IK 支持价格区间、发布时间等筛选和高亮排序，RabbitMQ 异步同步索引，避免搜索服务影响主业务。'),('高并发互动：','使用 Redis Hash + HINCRBY 实现计数，String + INCR + TTL 实现限频，Set + SISMEMBER 实现收藏去重，Quartz 批量回写 MySQL。')])
        project(d,'云泊车海  —  多维传感智慧停车场系统','2025.04 - 2025.09','Spring Boot · MyBatis-Plus · MySQL · Redis · Activiti7 · Spring Security + JWT · Vue2 · WebSocket · Quartz','面向停车场运营方的车位管理与安全监测系统，团队基于 RuoYi 搭建并整合红外、视觉识别及环境传感器数据。',[('实时告警：','设计 API Key 鉴权和四级告警，按传感器类型、阈值与持续时间判定正常/警告/危险/紧急状态，入库后通过 WebSocket 广播。'),('业务流程：','使用 Activiti7 实现巡检审批流，支持 UEL 动态绑定审批人、多级条件分支、BusinessKey 关联单据与流程图实时高亮。'),('计费与数据：','实现自然日分段、按时费率、夜间优惠和日封顶规则，统一车位、车场、订单、传感器等核心表管理，高频查询使用 Redis 加速。')])
        heading(d,'实习经历'); para(d,'亚信科技（中国）沈阳分公司  —  后端开发实习  |  2026.03 - 2026.06',size=11)
        bullet(d,'接口维护与联调：','使用 Apifox 核对接口参数和返回数据，定位并修复接口缺陷 10+ 个，参与问题排查与回归验证，累计维护核心接口 20+ 个。')
        bullet(d,'模块开发与协作：','熟悉企业项目分层架构和业务逻辑，独立完成用户权限、基础数据管理等 4 个模块共 15+ 个接口，补充接口文档并参与单元测试。')
        heading(d,'技术能力'); para(d,'AI 应用：Spring AI、RAG、Embedding、ES 混合检索、BM25/KNN、RRF、Prompt 设计、SSE、Tool Calling、MCP、评测与引用溯源；',size=10.1)
        para(d,'后端工程：Java、Spring Boot、Spring Security + JWT、MyBatis-Plus、MySQL、Redis、Elasticsearch、RabbitMQ、Activiti7、WebSocket、Vue2；',size=10.1)
        para(d,'工程实践：熟悉服务端凭据透传、权限边界、超时重试、异步批量执行、日志排障、单元测试、Git、Maven、Docker。',size=10.1)
        heading(d,'证书与荣誉'); para(d,'《JAVA 程序员》职业技术证书（初级）；第十六届蓝桥杯省级三等奖（2025）；第十七届中国大学生计算机设计大赛省级二等奖（2024）；校级奖学金四次；CET-4（516）。',size=10.1)
    else:
        heading(d,'个人定位'); para(d,'聚焦 Java 后端与 AI Agent 应用开发，具备 Spring Boot、Spring AI、RAG、MCP 和业务系统工程化经验，能够独立完成需求拆解、接口设计、功能实现到测试验证的闭环。',size=10.3)
        heading(d,'实习经历'); para(d,'亚信科技（中国）沈阳分公司  —  后端开发实习  |  2026.03 - 2026.06',size=11)
        bullet(d,'接口与模块开发：','定位并修复接口缺陷 10+ 个，累计维护核心接口 20+ 个；独立完成用户权限、基础数据管理等 4 个模块共 15+ 个接口。')
        bullet(d,'工程协作：','参与通用组件和单元测试建设，补充接口文档，坚持代码 Review，熟悉企业项目分层架构和联调流程。')
        heading(d,'项目经历'); project(d,'沧巡智助  —  智慧停车运营与 AI Agent 平台','2026.07 - 至今','Java 17 · Spring Boot 3 · Spring AI · Elasticsearch · MCP · SSE · JWT · 原业务 Java 8 / Spring Boot 2','在智慧停车系统之上新增独立 Agent 服务层，提供运营查询、设备诊断、知识问答与巡检协同。',[('Agent 编排与安全：','实现 RouteAgent + Supervisor 多 Agent 调度，结合只读工具白名单、JWT 权限透传、证据上下文和人工确认约束模型边界。'),('交互与工具：','实现 SSE 四类事件流式输出、LOCAL/MCP 双模式 Tool Calling、超时重试和错误收敛；修复 MCP 转换导致的请求元数据丢失问题。'),('评测与结果：','建设固定用例评测中心，支持批量执行与自动评分；当前 14 条用例全部通过，路由、内容、安全三项通过率均为 100%，平均耗时 10.4 秒。')])
        project(d,'趣合集  —  二次元周边内容与交易平台','2026.03 - 2026.06','Spring Cloud Alibaba · Elasticsearch · Redis · RabbitMQ · MySQL · LLM API（DeepSeek）','参与微服务内容与交易平台建设，负责 RAG 问答、全文检索和互动能力。',[('RAG 与检索：','实现 ES BM25 + KNN 双路召回、RRF 融合、角色化 Prompt 和引用溯源；支持价格、时间等条件筛选与高亮排序。'),('缓存与异步：','使用 Redis Hash/String/Set 完成计数、限频和去重，RabbitMQ 异步同步索引，Quartz 批量回写 MySQL。')])
        project(d,'云泊车海  —  多维传感智慧停车场系统','2025.04 - 2025.09','Spring Boot · MyBatis-Plus · MySQL · Redis · Activiti7 · WebSocket · Vue2','面向停车场运营的车位管理与安全监测系统，负责后端管理、告警推送、计费结算和审批流程。',[('后端能力：','实现 API Key 鉴权、四级告警、WebSocket 推送、分段计费、Activiti7 动态审批和核心业务表设计。')])
        project(d,'沧巡智助  —  智慧停车运营与 AI Agent 平台','2026.07 - 至今','Java 17 · Spring Boot 3 · Spring AI · MCP · SSE · Elasticsearch · JWT','在原有 Java 8 / Spring Boot 2 业务系统旁新增独立 Agent 服务层，负责后端接口、权限透传与模型交互的工程化落地。',[('服务设计：','保留原业务服务作为唯一事实来源，通过只读工具白名单提供运营查询、设备诊断、知识问答与巡检协同能力。'),('多 Agent 编排：','实现 RouteAgent + Supervisor 意图路由，支持结构化 JSON 解析、未知枚举回退、意图澄清与专业 Agent 串行调度。'),('安全与可靠性：','使用 JWT + ToolContext 透传用户身份，加入服务端复核、超时重试、SSE 分阶段事件和人工确认机制，避免模型越权写入。'),('评测结果：','建设固定用例评测中心，当前 14 条用例全部通过，路由、内容、安全三项通过率均为 100%，平均耗时 10.4 秒。')])
        heading(d,'技术能力'); para(d,'Java 后端：Java、Spring Boot、MyBatis-Plus、Spring Security + JWT、MySQL、Redis、Elasticsearch、WebSocket；',size=10.1)
        para(d,'AI 应用：Spring AI、RAG、Embedding、BM25/KNN、RRF、Prompt、SSE、Tool Calling、MCP；',size=10.1)
        para(d,'工程工具：Spring Cloud Alibaba、RabbitMQ、Activiti7、Quartz、Vue2、Linux、Git、Maven、Docker。',size=10.1)
        heading(d,'证书与荣誉'); para(d,'《JAVA 程序员》职业技术证书（初级）；第十六届蓝桥杯省级三等奖（2025）；第十七届中国大学生计算机设计大赛省级二等奖（2024）；校级奖学金四次；CET-4（516）。',size=10.1)
    names={'综合版':'吴志鸿-后端+Agent开发-2027届-优化综合版.docx','backend':'吴志鸿-Java后端开发-2027届.docx','agent':'吴志鸿-Agent应用开发-2027届.docx'}
    return save(d,names[kind])

if __name__=='__main__':
    for k in ['综合版','backend','agent']: print(build(k))
