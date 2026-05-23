package exception;

/**
 * 本地存储相关异常。
 *
 * 用于表示文章数据、订阅关键词等文件保存或读取失败的问题。
 */
public class StorageException extends RuntimeException {
    public StorageException(String message) {
        super(message);
    }

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
