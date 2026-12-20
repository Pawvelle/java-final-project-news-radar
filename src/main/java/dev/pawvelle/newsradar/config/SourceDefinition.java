package dev.pawvelle.newsradar.config;

public record SourceDefinition(
        String id,
        String name,
        SourceType type,
        boolean enabled,
        String url,
        String paginationTemplate,
        int maxPages,
        String itemSelector,
        String titleSelector,
        String linkSelector,
        String dateSelector,
        String listContentSelector,
        String detailContentSelector,
        boolean fetchDetail
) {
    public SourceDefinition {
        id = id == null ? "" : id.trim();
        name = name == null ? "" : name.trim();
        if (type == null) {
            throw new ConfigException("资讯源类型不能为空");
        }
        url = url == null ? "" : url.trim();
        paginationTemplate = blankToEmpty(paginationTemplate);
        itemSelector = blankToEmpty(itemSelector);
        titleSelector = blankToEmpty(titleSelector);
        linkSelector = blankToEmpty(linkSelector);
        dateSelector = blankToEmpty(dateSelector);
        listContentSelector = blankToEmpty(listContentSelector);
        detailContentSelector = blankToEmpty(detailContentSelector);
    }

    public void validate() {
        if (!id.matches("[a-z0-9][a-z0-9-]{0,63}")) {
            throw new ConfigException("资讯源标识需为小写字母、数字或短横线：" + id);
        }
        if (name.isBlank()) {
            throw new ConfigException("资讯源名称不能为空");
        }
        if (url.isBlank()) {
            throw new ConfigException("资讯源地址不能为空：" + id);
        }
        if (type == SourceType.HTML && itemSelector.isBlank()) {
            throw new ConfigException("HTML 资讯源缺少列表项选择器：" + id);
        }
        if (maxPages < 1) {
            throw new ConfigException("maxPages 必须大于 0：" + id);
        }
    }

    public String pageUrl(int page) {
        if (page <= 1 || paginationTemplate.isBlank()) {
            return url;
        }
        return paginationTemplate.replace("{page}", Integer.toString(page));
    }

    public SourceDefinition withEnabled(boolean value) {
        return new SourceDefinition(
                id, name, type, value, url, paginationTemplate, maxPages,
                itemSelector, titleSelector, linkSelector, dateSelector,
                listContentSelector, detailContentSelector, fetchDetail
        );
    }

    private static String blankToEmpty(String value) {
        return value == null ? "" : value.trim();
    }
}
