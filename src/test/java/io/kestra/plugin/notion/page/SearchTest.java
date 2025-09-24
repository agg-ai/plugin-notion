package io.kestra.plugin.notion.page;

import io.kestra.core.models.property.Property;
import io.kestra.plugin.notion.NotionConnection;
import io.kestra.plugin.notion.NotionResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

/**
 * Unit tests for Search task structure and builder.
 * These tests avoid real API calls and validate type contracts and builder
 * behavior.
 */
class SearchTest {

    private Search search;

    @BeforeEach
    void setUp() {
        search = Search.builder().build();
    }

    @Test
    void testBuilderPattern() {
        Search task = Search.builder()
                .apiToken(Property.ofValue("test-token"))
                .query(Property.ofValue("meeting"))
                .pageSize(Property.ofValue(10))
                .startCursor(Property.ofValue("abc"))
                .sortTimestamp(Property.ofValue("last_edited_time"))
                .sortDirection(Property.ofValue("descending"))
                .build();

        assertThat(task, notNullValue());
        assertThat(task.getApiToken(), notNullValue());
        assertThat(task.getQuery(), notNullValue());
        assertThat(task.getPageSize(), notNullValue());
        assertThat(task.getStartCursor(), notNullValue());
        assertThat(task.getSortTimestamp(), notNullValue());
        assertThat(task.getSortDirection(), notNullValue());
    }

    @Test
    void testGetEndpoint() {
        assertThat(search.getEndpoint(), equalTo("/v1/search"));
    }

    @Test
    void testInheritance() {
        assertThat(search, instanceOf(NotionConnection.class));
        assertThat(search, instanceOf(io.kestra.core.models.tasks.RunnableTask.class));
    }

    @Test
    void testOutputShape() {
        NotionResponse item = new NotionResponse();
        Search.Output output = Search.Output.builder()
                .object("list")
                .results(List.of(item))
                .hasMore(false)
                .nextCursor(null)
                .type("page_or_database")
                .requestId("req-1")
                .resultsUri(java.net.URI.create("memory:///foo"))
                .build();

        assertThat(output, notNullValue());
        assertThat(output.getObject(), equalTo("list"));
        assertThat(output.getResults(), notNullValue());
        assertThat(output.getHasMore(), equalTo(false));
        assertThat(output.getType(), equalTo("page_or_database"));
        assertThat(output.getRequestId(), equalTo("req-1"));
        assertThat(output.getResultsUri(), notNullValue());
    }
}
