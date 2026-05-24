# 二师资讯雷达

## 一、项目简介

“二师资讯雷达”是一个 Java 面向对象程序设计期末项目，主要用于爬取湖北第二师范学院官网的通知公告和学校要闻，并将文章保存到本地。

程序支持查看最新资讯、关键词搜索、订阅关键词提醒、统计报告和历史归档浏览。项目使用 Jsoup 完成网页解析，使用文件 IO 保存历史文章、订阅关键词和最近一次成功爬取时间。

## 二、功能列表

### 1. 立即爬取最新资讯

程序会访问学校官网的通知公告和学校要闻栏目，提取文章标题、发布日期、链接和来源。

爬取完成后，系统会和本地历史文章进行对比，判断哪些文章是本次新增内容。

如果本次新增文章命中用户订阅关键词，系统会在控制台输出命中提示。

### 2. 关键词搜索

用户可以输入关键词，在已经保存的历史文章中搜索相关内容。

搜索范围包括文章标题、摘要和来源。

### 3. 管理订阅关键词

用户可以添加、查看、删除自己关注的关键词。

订阅关键词会保存到本地文件 `data/subscriptions.txt`，程序下次启动后仍然可以读取。

### 4. 查看统计报告

系统可以根据历史文章生成简单统计报告，包括：

- 历史文章总数
- 最近一次成功爬取时间
- 各栏目文章数量
- 订阅关键词命中次数
- 最近发布的文章

### 5. 浏览历史归档

系统会按发布日期倒序展示已经保存的历史文章，并支持分页浏览。

## 三、项目结构

```text
二师资讯雷达/
├── src/
│   ├── Main.java
│   ├── crawler/
│   │   ├── BaseCrawler.java
│   │   ├── NewsCrawler.java
│   │   └── NoticeCrawler.java
│   ├── exception/
│   │   ├── CrawlException.java
│   │   └── StorageException.java
│   ├── model/
│   │   └── Article.java
│   ├── service/
│   │   ├── ArticleService.java
│   │   └── SubscriptionService.java
│   ├── ui/
│   │   ├── ConsoleUI.java
│   │   └── TerminalStyle.java
│   └── storage/
│       └── FileStorage.java
├── lib/
│   └── jsoup-1.22.2.jar
├── data/
│   ├── articles.dat
│   ├── subscriptions.txt
│   └── last_crawl.txt
└── README.md
```

## 四、核心设计

### 1. 爬虫继承结构

项目使用 `BaseCrawler` 作为抽象父类，统一封装网页请求、列表解析、标题提取、链接处理、日期提取和 `Article` 对象创建逻辑。

`NoticeCrawler` 和 `NewsCrawler` 继承 `BaseCrawler`，分别提供栏目名称和栏目地址：

- `NoticeCrawler`：爬取通知公告栏目
- `NewsCrawler`：爬取学校要闻栏目

`ArticleService` 使用 `List<BaseCrawler>` 保存多个爬虫对象，并在爬取时统一循环调用 `crawl()` 方法，体现抽象类、继承、方法重写和多态。

### 2. 本地持久化

项目运行数据保存在 `data/` 目录下：

- `articles.dat`：使用对象序列化保存历史文章列表
- `subscriptions.txt`：使用文本文件保存订阅关键词，每行一个
- `last_crawl.txt`：使用文本文件保存最近一次成功爬取时间

判断新增文章时，程序会读取历史文章，把旧文章链接放入 `Set<String>`，再用本次爬取结果逐条对比。只要文章链接没有出现过，就认为是新增文章。

### 3. 终端式交互界面设计

本项目没有采用传统 GUI，而是使用面向终端的 Pixel Radar CLI 风格。界面设计结合 Claude Code 极简终端感和轻微像素风，通过克制的 ANSI 色彩、面板、卡片和小型 pixel cat 提升控制台交互体验。

`ui` 包只负责展示，包括菜单、提示符、文章卡片、统计报告面板和状态提示。爬取、搜索、订阅、归档、统计等后端业务逻辑仍由 `crawler`、`service`、`storage`、`model` 等包独立负责，界面层不会改变业务规则。

## 五、运行方式

### 1. 编译项目

在项目根目录下执行：

```bash
javac -encoding UTF-8 -cp lib/jsoup-1.22.2.jar -d out src/Main.java src/ui/TerminalStyle.java src/ui/ConsoleUI.java src/model/Article.java src/service/ArticleService.java src/service/SubscriptionService.java src/storage/FileStorage.java src/crawler/NoticeCrawler.java src/crawler/BaseCrawler.java src/crawler/NewsCrawler.java src/exception/CrawlException.java src/exception/StorageException.java
```

### 2. 运行项目

macOS 或 Linux：

```bash
java -cp out:lib/jsoup-1.22.2.jar Main
```

Windows：

```bash
java -cp out;lib/jsoup-1.22.2.jar Main
```

## 六、使用建议

第一次运行程序时，建议先选择菜单 `1. 立即爬取最新资讯`，让系统生成历史文章数据。

之后可以继续测试关键词搜索、订阅关键词、统计报告和历史归档功能。

如果要验证新增检测，可以连续执行两次“立即爬取最新资讯”：第一次会保存新文章，第二次通常会显示暂无新增文章。

## 七、涉及的 Java 知识点

本项目主要使用了以下 Java 知识点：

- 类和对象
- 抽象类、继承、方法重写和多态
- 构造方法、getter 和 setter
- 集合框架：`List`、`Set`、`Map`
- Stream API
- 文件 IO
- 对象序列化
- 异常处理
- 第三方库 Jsoup
