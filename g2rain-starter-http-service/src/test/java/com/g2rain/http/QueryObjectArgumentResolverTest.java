package com.g2rain.http;

import com.g2rain.common.model.PageSelectListDto;
import lombok.Getter;
import lombok.Setter;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpMethod;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.invoker.HttpRequestValues;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link QueryObjectArgumentResolver}：平铺、空值、集合、枚举、嵌套与深度上限。
 *
 * @author alpha
 * @since 2026/12/14
 */
class QueryObjectArgumentResolverTest {

    private final QueryObjectArgumentResolver resolver = new QueryObjectArgumentResolver(3);

    @Test
    void expandsFlatDtoSkipsNull() throws Exception {
        FlatDto dto = new FlatDto();
        dto.setName("n");
        dto.setAge(null);
        MultiValueMap<String, String> params = resolve(dto, "select", FlatDto.class);
        assertThat(params).containsEntry("name", List.of("n"));
        assertThat(params).doesNotContainKey("age");
    }

    @Test
    void expandsCollectionAsRepeatedParams() throws Exception {
        TagsDto dto = new TagsDto();
        dto.setTags(List.of("a", "b"));
        MultiValueMap<String, String> params = resolve(dto, "tags", TagsDto.class);
        assertThat(params.get("tags")).containsExactly("a", "b");
    }

    @Test
    void expandsEnumWithToString() throws Exception {
        EnumDto dto = new EnumDto();
        dto.setKind(SampleKind.ALPHA);
        MultiValueMap<String, String> params = resolve(dto, "kind", EnumDto.class);
        assertThat(params.get("kind")).containsExactly("ALPHA");
    }

    @Test
    void expandsPageSelectListDtoNestedQuery() throws Exception {
        PageSelectListDto<FlatDto> page = new PageSelectListDto<>();
        page.setPageNum(2);
        page.setPageSize(20);
        FlatDto query = new FlatDto();
        query.setName("x");
        page.setQuery(query);

        MultiValueMap<String, String> params = resolve(page, "page", PageSelectListDto.class);
        assertThat(params.get("pageNum")).containsExactly("2");
        assertThat(params.get("pageSize")).containsExactly("20");
        assertThat(params.get("query.name")).containsExactly("x");
    }

    @Test
    void exceedsMaxDepthThrowsWithPath() throws Exception {
        DeepDto root = new DeepDto();
        DeepDto d1 = new DeepDto();
        DeepDto d2 = new DeepDto();
        DeepDto d3 = new DeepDto();
        DeepDto d4 = new DeepDto();
        d4.setName("leaf");
        d3.setChild(d4);
        d2.setChild(d3);
        d1.setChild(d2);
        root.setChild(d1);

        assertThatThrownBy(() -> resolve(root, "deep", DeepDto.class))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("child.child.child.child");
    }

    @Test
    void ignoresAnnotatedOrNonGet() throws Exception {
        Method method = SampleApi.class.getMethod("annotated", FlatDto.class);
        MethodParameter parameter = new MethodParameter(method, 0);
        HttpRequestValues.Builder values = HttpRequestValues.builder().setHttpMethod(HttpMethod.GET);
        assertThat(resolver.resolve(new FlatDto(), parameter, values)).isFalse();

        Method post = SampleApi.class.getMethod("post", FlatDto.class);
        MethodParameter postParam = new MethodParameter(post, 0);
        HttpRequestValues.Builder postValues = HttpRequestValues.builder().setHttpMethod(HttpMethod.POST);
        assertThat(resolver.resolve(new FlatDto(), postParam, postValues)).isFalse();
    }

    @SuppressWarnings("unchecked")
    private MultiValueMap<String, String> resolve(Object argument, String methodName, Class<?> paramType)
        throws Exception {
        Method method = SampleApi.class.getMethod(methodName, paramType);
        MethodParameter parameter = new MethodParameter(method, 0);
        HttpRequestValues.Builder values = HttpRequestValues.builder().setHttpMethod(HttpMethod.GET);
        assertThat(resolver.resolve(argument, parameter, values)).isTrue();
        Field field = HttpRequestValues.Builder.class.getDeclaredField("requestParams");
        field.setAccessible(true);
        MultiValueMap<String, String> params = (MultiValueMap<String, String>) field.get(values);
        return params != null ? params : new LinkedMultiValueMap<>();
    }

    interface SampleApi {
        void select(FlatDto dto);

        void tags(TagsDto dto);

        void kind(EnumDto dto);

        void page(PageSelectListDto<FlatDto> dto);

        void deep(DeepDto dto);

        void annotated(@RequestParam FlatDto dto);

        void post(FlatDto dto);
    }

    enum SampleKind {
        ALPHA
    }

    @Getter
    @Setter
    static class FlatDto {
        private String name;
        private Integer age;
    }

    @Getter
    @Setter
    static class TagsDto {
        private List<String> tags;
    }

    @Getter
    @Setter
    static class EnumDto {
        private SampleKind kind;
    }

    @Getter
    @Setter
    static class DeepDto {
        private String name;
        private DeepDto child;
    }
}
