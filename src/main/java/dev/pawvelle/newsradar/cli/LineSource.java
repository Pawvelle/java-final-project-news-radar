package dev.pawvelle.newsradar.cli;

import java.util.Optional;

/**
 * 交互输入。管道和测试走逐行读取，真实终端可以换成带历史和补全的实现。
 */
public interface LineSource {
    Optional<String> readLine();

    default Optional<String> readLine(String prompt, String status) {
        return readLine();
    }

    default boolean editing() {
        return false;
    }
}
