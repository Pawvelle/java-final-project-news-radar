package dev.pawvelle.newsradar.store;

@FunctionalInterface
interface SqlCall<T> {
    T run() throws Exception;
}
