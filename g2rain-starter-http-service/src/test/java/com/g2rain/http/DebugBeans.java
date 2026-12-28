package com.g2rain.http;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.restclient.autoconfigure.RestClientBuilderConfigurer;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.client.loadbalancer.DeferringLoadBalancerInterceptor;
import org.springframework.cloud.client.loadbalancer.reactive.DeferringLoadBalancerExchangeFilterFunction;
import org.springframework.context.ApplicationContext;
import org.springframework.web.client.support.RestClientHttpServiceGroupConfigurer;
import java.util.Arrays;
@SpringBootTest(classes = DebugBeans.TestApp.class,
    properties = "spring.cloud.discovery.client.simple.instances.demo[0].uri=http://localhost:8080")
class DebugBeans {
  @Autowired ApplicationContext ctx;
  @Test void dump() {
    System.out.println("InternalHttpClients=" + ctx.getBeanNamesForType(InternalHttpClients.class).length);
    System.out.println("InternalWebClients=" + ctx.getBeanNamesForType(InternalWebClients.class).length);
    System.out.println("RestClientGroup=" + ctx.getBeanNamesForType(RestClientHttpServiceGroupConfigurer.class).length);
    System.out.println("RestClientBuilderConfigurer=" + ctx.getBeanNamesForType(RestClientBuilderConfigurer.class).length);
    System.out.println("DeferringLB=" + ctx.getBeanNamesForType(DeferringLoadBalancerInterceptor.class).length);
    System.out.println("DeferringFilter=" + ctx.getBeanNamesForType(DeferringLoadBalancerExchangeFilterFunction.class).length);
    Arrays.stream(ctx.getBeanDefinitionNames()).filter(n -> n.toLowerCase().contains("http") || n.toLowerCase().contains("load") || n.toLowerCase().contains("rest") || n.toLowerCase().contains("webclient")).sorted().forEach(System.out::println);
  }
  @SpringBootApplication static class TestApp {}
}
