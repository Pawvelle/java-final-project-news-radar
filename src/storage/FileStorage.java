package storage;

import exception.StorageException;
import model.Article;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 负责把程序数据保存到本地文件，也负责从本地文件读取数据。
 *
 * 这个类相当于程序的“本地仓库”：
 * 1. 文章数据保存到 data/articles.dat
 * 2. 订阅关键词保存到 data/subscriptions.txt
 * 3. 最近一次爬取时间保存到 data/last_crawl.txt
 */
public class FileStorage {
    // 数据统一放在项目目录下的 data 文件夹中。
    private static final String DATA_DIR = "data";

    // File.separator 会根据操作系统自动选择路径分隔符，例如 macOS/Linux 是 "/"，Windows 是 "\"。
    private static final String ARTICLES_FILE = DATA_DIR + File.separator + "articles.dat";
    private static final String SUBSCRIPTIONS_FILE = DATA_DIR + File.separator + "subscriptions.txt";
    private static final String LAST_CRAWL_FILE = DATA_DIR + File.separator + "last_crawl.txt";
    private static final String DEFAULT_LAST_CRAWL_TIME = "暂无爬取记录";

    /**
     * 保存文章列表到 data/articles.dat。
     *
     * 这里使用 ObjectOutputStream，是因为 Article 已经实现了 Serializable，
     * Java 可以直接把 List<Article> 这样的对象写入文件。
     */
    public boolean saveArticles(List<Article> articles) {
        // try 后面的小括号里创建的流会在代码执行完后自动关闭，不需要手动 close()。
        try {
            // 写文件之前先确保 data 文件夹存在，否则 FileOutputStream 可能会因为目录不存在而报错。
            createDataDirIfNeeded();

            try (ObjectOutputStream outputStream = new ObjectOutputStream(new FileOutputStream(ARTICLES_FILE))) {
                // writeObject 会把整个文章列表一次性写入 articles.dat 文件。
                outputStream.writeObject(articles);
            }
            return true;
        } catch (Exception e) {
            // 使用自定义异常封装底层错误，再输出友好提示，避免程序直接崩溃。
            handleStorageError("保存文章失败，请稍后重试。", e);
            return false;
        }
    }

    /**
     * 从 data/articles.dat 读取文章列表。
     * 如果文件不存在，返回空列表。
     */
    public List<Article> loadArticles() {
        File file = new File(ARTICLES_FILE);

        // 第一次运行程序时文件可能还没有创建，这种情况下直接返回空列表。
        if (!file.exists()) {
            return new ArrayList<>();
        }

        // 如果文件存在但内容为空，说明还没有真正保存过文章，也直接返回空列表。
        if (file.length() == 0) {
            System.out.println("文章数据文件为空，可能是第一次运行，将返回空列表。");
            return new ArrayList<>();
        }

        try (ObjectInputStream inputStream = new ObjectInputStream(new FileInputStream(file))) {
            // readObject 读出来的是 Object，先检查格式，再转换成 List<Article>。
            return convertToArticleList(inputStream.readObject());
        } catch (Exception e) {
            // 如果文件损坏、格式不对或读取失败，就返回空列表，保证后续代码还能继续运行。
            handleStorageError("读取文章失败，将返回空列表。", e);
            return new ArrayList<>();
        }
    }

    /**
     * 保存最近一次成功爬取时间到 data/last_crawl.txt。
     */
    public boolean saveLastCrawlTime(String crawlTime) {
        try {
            createDataDirIfNeeded();

            String savedTime = crawlTime == null ? "" : crawlTime.trim();
            if (savedTime.isEmpty()) {
                savedTime = DEFAULT_LAST_CRAWL_TIME;
            }

            try (BufferedWriter writer = new BufferedWriter(new FileWriter(LAST_CRAWL_FILE))) {
                writer.write(savedTime);
                writer.newLine();
            }
            return true;
        } catch (Exception e) {
            handleStorageError("保存上次爬取时间失败，请稍后重试。", e);
            return false;
        }
    }

    /**
     * 从 data/last_crawl.txt 读取最近一次成功爬取时间。
     * 文件不存在或内容为空时，返回友好默认值。
     */
    public String loadLastCrawlTime() {
        File file = new File(LAST_CRAWL_FILE);

        if (!file.exists() || file.length() == 0) {
            return DEFAULT_LAST_CRAWL_TIME;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line = reader.readLine();
            if (line == null || line.trim().isEmpty()) {
                return DEFAULT_LAST_CRAWL_TIME;
            }

            return line.trim();
        } catch (Exception e) {
            handleStorageError("读取上次爬取时间失败，将显示默认值。", e);
            return DEFAULT_LAST_CRAWL_TIME;
        }
    }

    /**
     * 保存订阅关键词到 data/subscriptions.txt，每个关键词一行。
     *
     * 订阅关键词是普通字符串，所以用文本文件保存，打开文件也能直接看懂。
     */
    public void saveSubscriptions(Set<String> keywords) {
        try (BufferedWriter writer = createSubscriptionWriter()) {
            // Set 中不会有重复元素，所以这里写入的关键词天然是去重后的。
            for (String keyword : keywords) {
                // 写入一个关键词。
                writer.write(keyword);
                // 换行，让下一个关键词写到下一行。
                writer.newLine();
            }
        } catch (Exception e) {
            handleStorageError("保存订阅关键词失败，请稍后重试。", e);
        }
    }

    /**
     * 从 data/subscriptions.txt 读取订阅关键词。
     * 会去掉空行和关键词前后的空格。
     */
    public Set<String> loadSubscriptions() {
        // 使用 HashSet 保存关键词，可以自动去重。
        Set<String> keywords = new HashSet<>();
        File file = new File(SUBSCRIPTIONS_FILE);

        // 如果还没有保存过订阅关键词，就返回一个空集合。
        if (!file.exists()) {
            return keywords;
        }

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            // readLine() 每次读取一行；读到文件末尾时会返回 null，循环就结束。
            while ((line = reader.readLine()) != null) {
                // trim() 会去掉一行开头和结尾的空格，避免把 " Java " 当成包含空格的关键词。
                String keyword = line.trim();

                // 跳过空行，防止把空字符串也当成一个关键词。
                if (!keyword.isEmpty()) {
                    keywords.add(keyword);
                }
            }
        } catch (Exception e) {
            handleStorageError("读取订阅关键词失败，将返回空集合。", e);
        }

        return keywords;
    }

    /**
     * 创建订阅关键词写入流。
     *
     * 单独拆出这个方法，是为了让 try-with-resources 仍然能自动关闭 writer，
     * 同时把 data 目录创建失败也纳入异常处理。
     */
    private BufferedWriter createSubscriptionWriter() throws Exception {
        createDataDirIfNeeded();
        return new BufferedWriter(new FileWriter(SUBSCRIPTIONS_FILE));
    }

    /**
     * 把从 articles.dat 读取出的对象转换成文章列表。
     *
     * 如果文件内容不是 List，或者 List 中混入了非 Article 对象，
     * 就认为文章数据格式异常，返回空列表。
     */
    private List<Article> convertToArticleList(Object object) {
        List<Article> articles = new ArrayList<>();

        if (!(object instanceof List<?>)) {
            throw new StorageException("文章数据格式异常。");
        }

        List<?> rawList = (List<?>) object;
        for (Object item : rawList) {
            if (!(item instanceof Article)) {
                throw new StorageException("文章数据格式异常。");
            }

            articles.add((Article) item);
        }

        return articles;
    }

    /**
     * 统一处理文件读写异常。
     *
     * 这里会创建 StorageException 表示“存储层发生了异常”，
     * 但只输出友好提示，不继续向上抛出，避免影响已有菜单功能。
     */
    private void handleStorageError(String message, Exception cause) {
        StorageException storageException;

        if (cause instanceof StorageException) {
            storageException = (StorageException) cause;
        } else {
            storageException = new StorageException(message, cause);
        }

        String detail = storageException.getCause() == null
                ? storageException.getMessage()
                : storageException.getCause().getMessage();
        System.out.println(message + "错误信息：" + detail);
    }

    /**
     * 如果 data 文件夹不存在，就自动创建。
     */
    private void createDataDirIfNeeded() {
        File dataDir = new File(DATA_DIR);
        if (dataDir.exists()) {
            if (!dataDir.isDirectory()) {
                throw new StorageException("data 路径已存在，但不是文件夹。");
            }
            return;
        }

        // mkdirs() 可以创建多级目录；这里虽然只有 data 一层，用它也没问题。
        if (!dataDir.mkdirs()) {
            throw new StorageException("data 文件夹创建失败。");
        }
    }
}
