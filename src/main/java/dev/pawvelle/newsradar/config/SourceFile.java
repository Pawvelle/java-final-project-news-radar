package dev.pawvelle.newsradar.config;

final class SourceFile {
    private String id;
    private String name;
    private String type;
    private Boolean enabled;
    private String url;
    private String paginationTemplate;
    private Integer maxPages;
    private String itemSelector;
    private String titleSelector;
    private String linkSelector;
    private String dateSelector;
    private String listContentSelector;
    private String detailContentSelector;
    private Boolean fetchDetail;

    static SourceFile from(SourceDefinition source) {
        SourceFile file = new SourceFile();
        file.id = source.id();
        file.name = source.name();
        file.type = source.type().configValue();
        file.enabled = source.enabled();
        file.url = source.url();
        file.paginationTemplate = emptyToNull(source.paginationTemplate());
        file.maxPages = source.maxPages();
        file.itemSelector = emptyToNull(source.itemSelector());
        file.titleSelector = emptyToNull(source.titleSelector());
        file.linkSelector = emptyToNull(source.linkSelector());
        file.dateSelector = emptyToNull(source.dateSelector());
        file.listContentSelector = emptyToNull(source.listContentSelector());
        file.detailContentSelector = emptyToNull(source.detailContentSelector());
        file.fetchDetail = source.fetchDetail();
        return file;
    }

    SourceDefinition toDefinition() {
        SourceType sourceType = SourceType.parse(type);
        int pages = maxPages == null || maxPages < 1 ? 1 : maxPages;
        boolean active = enabled == null || enabled;
        boolean detail = fetchDetail == null ? sourceType == SourceType.HTML : fetchDetail;
        String title = blank(titleSelector) ? "a" : titleSelector;
        String link = blank(linkSelector) ? title : linkSelector;
        return new SourceDefinition(
                id,
                name,
                sourceType,
                active,
                url,
                paginationTemplate,
                pages,
                itemSelector,
                title,
                link,
                dateSelector,
                listContentSelector,
                detailContentSelector,
                detail
        );
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public String getUrl() {
        return url;
    }

    public void setUrl(String url) {
        this.url = url;
    }

    public String getPaginationTemplate() {
        return paginationTemplate;
    }

    public void setPaginationTemplate(String paginationTemplate) {
        this.paginationTemplate = paginationTemplate;
    }

    public Integer getMaxPages() {
        return maxPages;
    }

    public void setMaxPages(Integer maxPages) {
        this.maxPages = maxPages;
    }

    public String getItemSelector() {
        return itemSelector;
    }

    public void setItemSelector(String itemSelector) {
        this.itemSelector = itemSelector;
    }

    public String getTitleSelector() {
        return titleSelector;
    }

    public void setTitleSelector(String titleSelector) {
        this.titleSelector = titleSelector;
    }

    public String getLinkSelector() {
        return linkSelector;
    }

    public void setLinkSelector(String linkSelector) {
        this.linkSelector = linkSelector;
    }

    public String getDateSelector() {
        return dateSelector;
    }

    public void setDateSelector(String dateSelector) {
        this.dateSelector = dateSelector;
    }

    public String getListContentSelector() {
        return listContentSelector;
    }

    public void setListContentSelector(String listContentSelector) {
        this.listContentSelector = listContentSelector;
    }

    public String getDetailContentSelector() {
        return detailContentSelector;
    }

    public void setDetailContentSelector(String detailContentSelector) {
        this.detailContentSelector = detailContentSelector;
    }

    public Boolean getFetchDetail() {
        return fetchDetail;
    }

    public void setFetchDetail(Boolean fetchDetail) {
        this.fetchDetail = fetchDetail;
    }
}
