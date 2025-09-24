package io.kestra.plugin.notion.page;

import io.kestra.core.http.HttpRequest;
import io.kestra.core.models.annotations.Example;
import io.kestra.core.models.annotations.Plugin;
import io.kestra.core.models.property.Property;
import io.kestra.core.runners.RunContext;
import io.kestra.plugin.notion.NotionConnection;
import io.kestra.plugin.notion.NotionResponse;
import io.kestra.plugin.notion.SearchResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.SuperBuilder;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuperBuilder
@ToString
@EqualsAndHashCode
@Getter
@NoArgsConstructor
@Schema(title = "Search Notion pages", description = "Searches Notion content and returns pages that match the query.")
@Plugin(examples = {
        @Example(title = "Search pages by query", full = true, code = """
                id: notion_search_pages
                namespace: company.team

                tasks:
                  - id: search
                    type: io.kestra.plugin.notion.page.Search
                    apiToken: "{{ secret('NOTION_API_TOKEN') }}"
                    query: "meeting"
                    pageSize: 10
                """),
        @Example(title = "Search with pagination", full = true, code = """
                id: notion_search_pages_paged
                namespace: company.team

                tasks:
                  - id: search
                    type: io.kestra.plugin.notion.page.Search
                    apiToken: "{{ secret('NOTION_API_TOKEN') }}"
                    query: "project"
                    startCursor: "{{ vars.next_cursor | default(null) }}"
                """)
})
public class Search extends NotionConnection implements io.kestra.core.models.tasks.RunnableTask<Search.Output> {

    @Schema(title = "Query", description = "Full-text query to search for. Optional; empty lists recent items.")
    private Property<String> query;

    @Schema(title = "Page size", description = "Max results to return (Notion max 100).")
    private Property<Integer> pageSize;

    @Schema(title = "Start cursor", description = "A cursor value to paginate from.")
    private Property<String> startCursor;

    @Schema(title = "Sort timestamp", description = "Timestamp field to sort by: created_time or last_edited_time.")
    private Property<String> sortTimestamp;

    @Schema(title = "Sort direction", description = "Sort direction: ascending or descending.")
    private Property<String> sortDirection;

    @Override
    public Output run(RunContext runContext) throws Exception {
        var logger = runContext.logger();

        String renderedQuery = runContext.render(this.query).as(String.class).orElse("");
        Integer renderedPageSize = runContext.render(this.pageSize).as(Integer.class).orElse(null);
        String renderedStartCursor = runContext.render(this.startCursor).as(String.class).orElse(null);
        String renderedSortTimestamp = runContext.render(this.sortTimestamp).as(String.class).orElse(null);
        String renderedSortDirection = runContext.render(this.sortDirection).as(String.class).orElse(null);

        Map<String, Object> requestBody = new HashMap<>();
        if (renderedQuery != null) {
            requestBody.put("query", renderedQuery);
        }
        if (renderedPageSize != null) {
            requestBody.put("page_size", renderedPageSize);
        }
        if (renderedStartCursor != null && !renderedStartCursor.isBlank()) {
            requestBody.put("start_cursor", renderedStartCursor);
        }

        // Filter to pages only
        Map<String, Object> filter = Map.of(
                "property", "object",
                "value", "page");
        requestBody.put("filter", filter);

        // Optional sort
        if (renderedSortTimestamp != null && !renderedSortTimestamp.isBlank()) {
            Map<String, Object> sort = new HashMap<>();
            sort.put("timestamp", renderedSortTimestamp);
            if (renderedSortDirection != null && !renderedSortDirection.isBlank()) {
                sort.put("direction", renderedSortDirection);
            }
            requestBody.put("sort", sort);
        }

        String url = buildSearchURL();
        HttpRequest.HttpRequestBuilder requestBuilder = buildPostRequest(runContext, url, requestBody);

        logger.info("Searching Notion pages with query: '{}'", renderedQuery);
        SearchResponse response = makeCall(runContext, requestBuilder, SearchResponse.class);

        List<NotionResponse> results = response.getResults() != null ? response.getResults() : List.of();

        // Store raw results as maps for large payload handling
        List<Map<String, Object>> resultMaps = new ArrayList<>();
        for (NotionResponse r : results) {
            @SuppressWarnings("unchecked")
            Map<String, Object> asMap = mapper.convertValue(r, Map.class);
            resultMaps.add(asMap);
        }
        URI resultsUri = store(runContext, resultMaps);

        return Output.builder()
                .object(response.getObject())
                .type(response.getType())
                .requestId(response.getRequestId())
                .results(results)
                .resultsUri(resultsUri)
                .hasMore(Boolean.TRUE.equals(response.getHasMore()))
                .nextCursor(response.getNextCursor())
                .build();
    }

    @Getter
    @lombok.Builder
    public static class Output implements io.kestra.core.models.tasks.Output {
        @Schema(title = "Object", description = "Top-level type, typically 'list'.")
        private String object;
        @Schema(title = "Results URI", description = "URI to stored search results as ION records.")
        private URI resultsUri;

        @Schema(title = "Results", description = "Array of results as NotionResponse items.")
        private List<NotionResponse> results;

        @Schema(title = "Has more", description = "Whether there are more results.")
        private Boolean hasMore;

        @Schema(title = "Next cursor", description = "Cursor for fetching next page of results.")
        private String nextCursor;

        @Schema(title = "Type", description = "Search result type, e.g. 'page_or_database'.")
        private String type;

        @Schema(title = "Request ID", description = "Notion request identifier.")
        private String requestId;
    }

    @Override
    protected String getEndpoint() {
        return SEARCH_ENDPOINT;
    }
}
