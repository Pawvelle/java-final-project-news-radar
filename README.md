# News Radar

通用资讯雷达。按配置抓取 RSS、Atom 和网页列表，把文章增量写入本地 SQLite，再检索、订阅和导出。

[![Java](https://img.shields.io/badge/Java-21-f472b6)](https://openjdk.org/)
[![Maven](https://img.shields.io/badge/Maven-3.9+-ffafd7)](https://maven.apache.org/)
[![SQLite](https://img.shields.io/badge/SQLite-FTS5-c4b5fd)](https://www.sqlite.org/fts5.html)
[![Interface](https://img.shields.io/badge/interface-CLI-fff5f8)](https://github.com/Pawvelle/news-radar)

![News Radar 演示](docs/assets/demo.gif)

[观看完整演示视频 (MP4)](docs/assets/demo.mp4)

## 界面预览

| 欢迎与命令 | 列表与搜索 |
| --- | --- |
| ![欢迎卡片和帮助](docs/assets/welcome.png) | ![资讯列表和搜索](docs/assets/feed.png) |
| 正文阅读 | 来源与统计 |
| ![文章阅读器](docs/assets/reader.png) | ![来源和统计](docs/assets/stats.png) |

## 核心特性

- 配置驱动。RSS / Atom 直接可用；HTML 列表用 CSS 选择器描述地址、分页、标题、链接、日期和正文。
- Java 21 虚拟线程抓取。并发有上限，同一主机按间隔礼貌访问，超时和 5xx 会重试。单个来源失败不影响其他来源。
- SQLite WAL 存储，链接按规范化 URL 去重。全文检索使用 FTS5 trigram，多个关键词必须同时出现。
- 关键词订阅不区分大小写。新文章命中时在抓取结果里标出。
- 归档可导出为 Markdown 或 JSON。
- 交互终端沿用 Claude Code 的节奏：斜杠命令、JLine 方向键历史和 Tab 补全、24 位樱花粉主题。`--no-color`、`NO_COLOR` 和管道输入自动退回无转义的纯文本。

## 快速开始

需要 JDK 21 或更新版本，以及 Maven 3.9 或更新版本。

```bash
git clone https://github.com/Pawvelle/news-radar.git
cd news-radar
mvn clean package
java -jar target/news-radar.jar
```

不带子命令时进入交互模式。脚本和定时任务直接调用子命令：

```bash
java -jar target/news-radar.jar crawl
java -jar target/news-radar.jar list --page 1 --size 20
java -jar target/news-radar.jar search 发布 --sort date
java -jar target/news-radar.jar show 1
java -jar target/news-radar.jar sources
java -jar target/news-radar.jar subscriptions add 发布
java -jar target/news-radar.jar stats
java -jar target/news-radar.jar export --format md --out data/news-radar.md
```

常用参数：

| 参数 | 作用 |
| --- | --- |
| `--config <文件>` | 资讯源配置，默认 `config/sources.json` |
| `--db <文件>` | SQLite 数据库，默认使用配置里的路径 |
| `--no-color` | 关闭颜色和动画。环境变量 `NO_COLOR` 效果相同 |

数据库默认写在 `data/news-radar.db`。

## 交互命令

直接输入关键词会搜索归档。输入文章编号会打开正文。列表和搜索结果里，`n` / `p` 翻页，`q` 返回。

| 命令 | 作用 |
| --- | --- |
| `/crawl [标识]` | 抓取已启用的来源；写了标识时只抓这一个 |
| `/list [页]` | 按页列出归档，可用 `--source` 过滤 |
| `/search 关键词` | 多个词同时匹配标题、摘要、正文和来源 |
| `/show 编号` | 阅读一篇文章 |
| `/sources` | 查看来源；后接 `enable`、`disable` 或 `add` |
| `/sub add 关键词` | 添加订阅。`/sub remove` 删除，`/subscriptions` 同等 |
| `/stats` | 文章、来源、订阅和最近爬取 |
| `/export [md\|json]` | 导出归档 |
| `/help` | 查看命令 |
| `/clear` | 清屏 |
| `/exit` | 退出。`Ctrl+D` 同样退出 |

## 配置资讯源

默认文件是 `config/sources.json`。`concurrency` 是同时进行的请求上限，`politenessDelayMillis` 是同一主机两次请求的间隔。

RSS 和 Atom 都用 `rss`。程序自行识别格式。

```json
{
  "id": "bbc-news",
  "name": "BBC News",
  "type": "rss",
  "enabled": false,
  "url": "https://feeds.bbci.co.uk/news/rss.xml",
  "fetchDetail": false
}
```

HTML 列表用 CSS 选择器。第 1 页用 `url`，从第 2 页起把 `paginationTemplate` 里的 `{page}` 换成页码。某一页没有新链接就停止。

```json
{
  "id": "hue-notice",
  "name": "湖北第二师范学院 · 通知公告",
  "type": "html",
  "enabled": true,
  "url": "https://www.hue.edu.cn/14857/list.htm",
  "paginationTemplate": "https://www.hue.edu.cn/14857/list{page}.htm",
  "maxPages": 3,
  "itemSelector": ".col_news_list ul.news_list li.news",
  "titleSelector": ".news_title a",
  "linkSelector": ".news_title a",
  "dateSelector": ".news_meta",
  "detailContentSelector": ".wp_articlecontent, .Article_Content, #vsb_content, .v_news_content",
  "fetchDetail": true
}
```

仓库里还放了一份学校要闻的 HTML 源，以及默认关闭的 GitHub Blog。也可以用 `sources add` 在命令行里追加来源。

## 项目结构与测试

```text
cli/        参数、交互shell、主题和终端组件
config/     资讯源配置的读取与修改
fetch/      HTTP 抓取、重试、并发和礼貌间隔
parse/      HTML 列表、详情页、RSS / Atom
crawl/      按来源抓取，失败互相隔离
store/      SQLite、FTS5、订阅和爬取记录
service/    抓取、检索、订阅和导出
domain/     文章、分页和统计
```

测试使用本地 HTML、RSS、Atom 样本和本机 HTTP 服务，不访问外网。

```bash
mvn test
```
