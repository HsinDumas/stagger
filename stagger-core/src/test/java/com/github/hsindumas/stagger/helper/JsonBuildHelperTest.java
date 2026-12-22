package com.github.hsindumas.stagger.helper;

import com.github.hsindumas.stagger.builder.ProjectDocConfigBuilder;
import com.github.hsindumas.stagger.model.ApiConfig;
import com.github.hsindumas.stagger.model.ApiParam;
import com.github.hsindumas.stagger.model.BodyAdvice;
import com.github.hsindumas.stagger.model.DocJavaMethod;
import com.github.hsindumas.stagger.model.SourceCodePath;
import com.github.hsindumas.stagger.template.SpringBootDocBuildTemplate;
import com.github.hsindumas.stagger.utils.DocUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * @author muyuanjin
 * @author HsinDumas
 * @date 2024/5/16 下午7:15
 */
class JsonBuildHelperTest {

    @Test
    void shouldApplyResponseAdviceExactlyOnce(@TempDir Path root) throws IOException {
        Path api = Files.createDirectories(root.resolve("api"));
        Files.writeString(api.resolve("Response.java"), "package api; public class Response<T> { public T data; }");
        Files.writeString(
                api.resolve("ResponseItem.java"), "package api; public class ResponseItem { public String id; }");
        Files.writeString(
                root.resolve("Controller.java"),
                "import api.Response; import api.ResponseItem;\n"
                    + "public interface Controller { Response<ResponseItem> wrapped(); api.ResponseItem plain(); }");
        ApiConfig config = new ApiConfig();
        config.setSourceCodePaths(SourceCodePath.builder().setPath(root.toString()));
        ProjectDocConfigBuilder builder = new ProjectDocConfigBuilder(config, null);
        config.setResponseBodyAdvice(BodyAdvice.builder().setClassName("api.Response"));
        List<?> methods = DocUtil.getClassMethods(builder.getClassByName("Controller"));
        Assertions.assertEquals(2, methods.size());
        for (Object method : methods) {
            DocJavaMethod doc = DocJavaMethod.builder().setJavaMethod(method);
            List<ApiParam> params = new SpringBootDocBuildTemplate().buildReturnApiParams(doc, builder);
            Assertions.assertEquals(
                    List.of("data", "id"),
                    params.stream().map(ApiParam::getSourceField).toList());
            String json = JsonBuildHelper.buildReturnJson(doc, builder);
            Assertions.assertEquals(1, json.split("\"data\"", -1).length - 1, json);
            Assertions.assertTrue(json.contains("\"id\""), json);
        }
    }

    /**
     * com.github.hsindumas.stagger.helper.JsonBuildHelper#buildJson issue:NPE in
     * JsonBuildHelper #789
     */
    @Test
    void testBuildJsonWithNPE() {
        ApiConfig apiConfig = new ApiConfig();
        JavaProjectBuilder projectBuilder = JavaProjectBuilderHelper.create();
        Assertions.assertNotNull(projectBuilder.getClassByName(getClass().getName()));
        Object taskType = projectBuilder.getClassByName(Task.class.getName());
        Assertions.assertNotNull(taskType);
        Assertions.assertFalse(DocUtil.getClassMethods(taskType).isEmpty());
        ProjectDocConfigBuilder builder = new ProjectDocConfigBuilder(apiConfig, projectBuilder);
        Assertions.assertNull(builder.getClassByName(getClass().getName()));
        Assertions.assertNotNull(builder.getClassByName(Task.class.getName()));
        Assertions.assertFalse(DocUtil.getClassMethods(builder.getClassByName(Task.class.getName()))
                .isEmpty());
        String json = JsonBuildHelper.buildJson(
                Task.class.getName(),
                Task.class.getCanonicalName(),
                false,
                0,
                new HashMap<>(16),
                new HashSet<>(),
                new HashSet<>(),
                builder);
        Assertions.assertNotNull(json);
        Assertions.assertTrue(json.contains("taskType"));
    }

    interface Serialize<T extends Serialize<T>> {

        @SuppressWarnings("unchecked")
        default Class<T> getOriginalClass() {
            return (Class<T>) this.getClass();
        }
    }

    public static class Task implements Serialize<Task> {

        private String taskType;

        public String getTaskType() {
            return taskType;
        }

        public void setTaskType(String taskType) {
            this.taskType = taskType;
        }
    }
}
