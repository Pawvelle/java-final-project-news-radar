package exception;

/**
 * 爬虫相关异常。
 *
 * 用于表示网络请求失败、页面结构变化、文章解析失败等问题。
 */
public class CrawlException extends RuntimeException {
    public CrawlException(String message) {
        super(message);
    }

    public CrawlException(String message, Throwable cause) {
        super(message, cause);
    }
}
