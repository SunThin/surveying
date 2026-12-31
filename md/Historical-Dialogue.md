# Historical-Dialogue

> 本文件记录开发过程中的会话原文（用户与助手文本消息，排除思考/工具调用/附件）。
> 追加时按时间顺序，用 `## 用户` / `## 助手` 分段。

---

## 2026-12-29 起：Surveying 模组 NeoForge 1.21.1 → Forge 1.20.1 移植

### 用户
读取全局claude.md,这个项目是我的E:\Minecraft Mod Exploit\project\Surveying项目的低版本移植，源代码就在本机，由你进行移植工作

### 助手
（助手阅读源项目全部 35 个 Java 文件、4 个 Mixin、资源文件后，询问 modid 用哪个）

### 用户
移植到 Forge 后，modid（注册命名空间）用「surveying（与原版一致）」

### 助手
（完成 NeoForge 1.21.1 → Forge 1.20.1 移植：注册/网络/SavedData/配置/事件/方块 API/音效/数据组件/Mixin 全面适配，数据文件单复数目录、配方 result 格式、药水 components→nbt 修正；清理了 MDK 模板残留。构建成功，产出 surveying-1.0.2.jar）

### 用户
版本改成1.0.2-forge，顺便记录1.20.1和1.21.1的差异md

### 助手
（版本号改为 1.0.2-forge，创建 md/1.20.1_1.21.1_DIFFERENCES.md 记录 13 大类差异）

### 用户
[崩溃日志：NoSuchMethodException: sunthin.surveying.Surveying.<init>()]

### 助手
（根因：Forge 1.20.1 的 @Mod 构造器只认无参构造，不支持 IEventBus 注入。改为无参构造 + FMLJavaModLoadingContext.get().getModEventBus()。同步修正全局 CLAUDE.md 与项目 md 里「只认无参或 IEventBus」的错误说法）

### 用户
第一个问题，游戏初始界面的"测量学设置"变成了一个小按钮，长度只有原来大按钮的一半

### 助手
（根因：Forge 1.20.1 标题界面 Mods 按钮是 98px 半宽，源逻辑复制了它的宽度。修复：ModMenuHandler 按钮宽度固定 200px）

### 用户
另外，初始界面的该按钮也无法正常点击，点击后界面无法正常更换，而是会测量学界面与初始界面同时存在，且鼠标移动到测量学按钮上面时的toolips也会异常一直存在，鼠标移开后也没有消失

### 助手
（根因：1.20.1 的 Screen.render() 不自动画背景，自定义 Screen 需在 render() 里显式调 this.renderBackground(graphics)。给 6 个自定义界面补上）

### 用户
解决了，还有一个问题，全站仪视界下全站仪方块模型没有隐藏

### 助手
（排查 mixin。先后确认：renderBatched 目标方法、setSectionDirtyWithNeighbors 链路、mixin 注册/refmap 均正常。发现 mixin 类被 Java 17 编译成 class 版本 61，Forge 1.20.1 运行时 Mixin 0.8.5 处理不了，@Inject 静默失效。于是把整个 mod 用 --release 13 编译（class 57），并把 Java 14+ 语法全部降级：record→普通类、switch 箭头→老式 switch、instanceof 模式匹配→instanceof+强转；同时把 compileClasspath 的 TargetJvmVersion 固定回 17 以通过 Forge 依赖解析）

### 用户
方块模型没能隐藏

### 助手
（继续排查，加诊断日志确认注入是否被调用。期间一度因添加的 public static 方法违反 mixin 规则导致崩溃 InvalidMixinException）

### 用户
我已经让外部agent解决了，没你的事情了，清理掉日志并记录上下文

### 助手
（外部 agent 已解决：根因是 Forge 1.20.1 给 BlockRenderDispatcher 额外加了一个 9 参 renderBatched(..., ModelData, RenderType) 重载，且该 Forge 新增方法没有 SRG 映射、运行时保留字面名，需用 remap=false 注入；区块编译器调的是这个 9 参版而非 7 参版。助手清理了调试日志并记录本上下文）
