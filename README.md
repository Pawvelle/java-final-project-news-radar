# News Radar

News Radar（资讯雷达）是一个本地命令行工具。它按配置抓取 RSS、Atom 和网页列表，把新文章增量写入 SQLite，并提供检索、订阅和导出。来源不写死在代码里，换一份配置就能监控别的站点。

## 获取

```bash
git clone https://github.com/Pawvelle/news-radar.git
cd news-radar
mvn -q package
java -jar target/news-radar.jar --help
```

## 功能

- RSS 2.0 与 Atom 开箱可用，不需要为每个站点写代码
- HTML 列表由 CSS 选择器描述：列表地址、分页模板、条目、标题、链接、日期和正文
- 多页增量抓取，某一页没有新链接时停止继续翻页
- 新文章会抓取详情页，生成摘要和正文；外部页面失败时保留条目，不中断整个来源
- 来源之间隔离失败，并限制并发和请求间隔
- 多关键词检索（同时满足），可按相关度或发布日期排序，并在结果中标出关键词
- 订阅词不区分大小写，重复词只保留一条，新文章命中时给出摘要
- 文章可导出为 Markdown 或 JSON

## 环境

需要 Java 21 和 Maven 3.8 以上。在仓库根目录执行 `mvn -q package` 后，用 `java -jar target/news-radar.jar` 启动。

## 快速开始

```bash
java -jar target/news-radar.jar
```

不带命令时进入交互模式。启动时会先画一张欢迎卡片，左边居中是半块字符拼成的小猫。在真正的终端里，标题会扫过一道樱花高光，小猫下蹲、跳起、眨眼甩尾，大约一秒多后停住；抓取时另有粉色星芒和滑动进度条。管道、`NO_COLOR` 和 `--no-color` 下这些动画会自动关掉，只留下最后一帧。

输入区是一条横线和 `❯`，下面是状态条。在真正的终端里可以用方向键翻命令历史，Tab 补全斜杠命令和来源标识；管道输入仍是逐行读取。列表和搜索结果里，`n` / `p` 翻页，输入编号阅读，`q` 返回。直接打关键词就搜索，斜杠命令如下：

```text
/crawl [标识]          抓取已启用的来源
/list [页]             按页列出文章
/search 关键词         多个词同时匹配
/show 编号             查看正文
/sources               查看来源，后面可接 enable、disable、add
/sub add 关键词        添加订阅，remove 则删除
/stats                 查看统计
/export [md|json]      导出归档
/help                  查看命令
/exit                  退出，Ctrl+D 同样退出
```

子命令适合脚本和定时任务：

```bash
java -jar target/news-radar.jar crawl
java -jar target/news-radar.jar list
java -jar target/news-radar.jar search 奖学金 通知
java -jar target/news-radar.jar show 1
java -jar target/news-radar.jar sources
java -jar target/news-radar.jar subscriptions add 奖学金
java -jar target/news-radar.jar stats
java -jar target/news-radar.jar export --format md --out data/news-radar.md
```

数据库默认是 `data/news-radar.db`。可以用 `--db` 和 `--config` 换位置。终端不是 TTY，或设置了 `NO_COLOR` / `--no-color` 时，输出不带颜色。

## 命令

| 命令 | 作用 |
| --- | --- |
| `crawl [--source 标识]` | 抓取已启用的来源；写了标识时只抓这一个，即使它当前停用 |
| `list [--source 标识] [--page n] [--size n]` | 按发布日期列出归档 |
| `search 词... [--sort relevance\|date] [--limit n]` | 在标题、摘要、正文和来源中查找，多个词都要出现 |
| `show 编号` | 查看链接、摘要和正文 |
| `sources` | 列出来源 |
| `sources enable/disable 标识` | 启用或停用，并写回配置 |
| `sources add ...` | 添加来源 |
| `subscriptions` | 列出订阅词 |
| `subscriptions add/remove 关键词` | 添加或删除订阅词 |
| `stats` | 文章数、来源、订阅命中和最近爬取 |
| `export [--format md\|json] [--out 文件]` | 导出归档 |

某个来源失败时，`crawl` 会写明原因和该来源已经入库的数量，并以退出码 1 结束。其余来源的结果仍然保留。

## 配置来源

默认文件是 `config/sources.json`。

```json
{
  "database": "data/news-radar.db",
  "concurrency": 4,
  "timeoutMillis": 15000,
  "retries": 2,
  "politenessDelayMillis": 400,
  "userAgent": "NewsRadar/1.0",
  "sources": []
}
```

`concurrency` 是同时进行的请求上限。`politenessDelayMillis` 是同一主机两次请求之间的间隔。`retries` 只对超时、连接失败和 408 / 429 / 5xx 重试。

### RSS / Atom

`type` 写 `rss`。Atom 也用这个类型，程序会自行识别。

```bash
java -jar target/news-radar.jar sources add \
  --type rss \
  --id bbc-news \
  --name "BBC News" \
  --url https://feeds.bbci.co.uk/news/rss.xml \
  --no-fetch-detail
```

`fetchDetail` 为真时，Feed 里的新链接会再抓一次详情页。仓库自带两个默认关闭的通用 Feed，需要时再启用。

### HTML 列表

第 1 页使用 `url`。从第 2 页起，把 `paginationTemplate` 里的 `{page}` 换成页码，例如 `list2.htm`、`list3.htm`。某一页没有新链接，或后面的页面是空的，就停止。

```bash
java -jar target/news-radar.jar sources add \
  --type html \
  --id hue-notice \
  --name "湖北第二师范学院 · 通知公告" \
  --url https://www.hue.edu.cn/14857/list.htm \
  --pagination "https://www.hue.edu.cn/14857/list{page}.htm" \
  --max-pages 3 \
  --item ".col_news_list ul.news_list li.news" \
  --title ".news_title a" \
  --link ".news_title a" \
  --date ".news_meta" \
  --detail ".wp_articlecontent, .Article_Content, #vsb_content" \
  --fetch-detail
```

| 字段 | 含义 |
| --- | --- |
| `itemSelector` | 列表中的一条 |
| `titleSelector` / `linkSelector` | 标题和链接，默认 `a` |
| `dateSelector` | 日期文本，支持 `2024-12-20`、`2024年12月20日` 和常见的 Feed 时间 |
| `listContentSelector` | 列表页上的可选摘要 |
| `detailContentSelector` | 详情页正文，可写多个选择器 |
| `maxPages` | 最多翻多少页 |

像 `mp.weixin.qq.com` 这样的外链如果打不开，或页面只是“请在微信中打开”，文章仍会入库，正文留空。

## 架构

```text
cli/            参数、交互菜单、表格和颜色
config/         sources.json 的读取与修改
fetch/          HTTP 抓取、重试、并发和礼貌间隔
parse/          HTML 列表、详情、RSS / Atom
crawl/          按来源抓取，失败互不影响
store/          SQLite、全文索引、订阅和爬取记录
service/        把抓取、检索、订阅、导出串起来
```

抓取、解析和存储都不直接打印。文章以规范化后的 URL 去重。检索在关键词都不少于三个字符时走 SQLite FTS5，否则按字段做不区分大小写的扫描；两种路径都要求每个词出现在标题、摘要、正文或来源中，并按标题、摘要、正文、来源加权排序。

## 测试

测试使用本地 HTML、RSS、Atom 样本和本机 HTTP 服务，不访问外网。

```bash
mvn test
```
