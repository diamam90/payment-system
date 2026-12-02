package com.example.individualsapi.configuration;

import com.example.currency.api.CurrencyApi;
import com.example.currency.api.CurrencyRateApi;
import com.example.payment.api.PaymentApi;
import com.example.payment.api.PaymentMethodApi;
import io.micrometer.observation.ObservationRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.*;
import org.springframework.http.client.support.BasicAuthenticationInterceptor;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import java.io.IOException;

@Configuration
@RequiredArgsConstructor
public class HttpServiceConfig {

    private final AppProperties properties;
    private final AdminTokenHolder tokenHolder;
    private final ObservationRegistry observationRegistry;

    @Bean
    CurrencyApi currencyApi(HttpServiceProxyFactory currateHttpServiceProxyFactory) {
        return currateHttpServiceProxyFactory.createClient(CurrencyApi.class);
    }

    @Bean
    CurrencyRateApi currencyRateApi(HttpServiceProxyFactory currateHttpServiceProxyFactory) {
        return currateHttpServiceProxyFactory.createClient(CurrencyRateApi.class);
    }

    @Bean
    RestClient currateRestClient() {
        return RestClient
                .builder()
                .observationRegistry(observationRegistry)
                .baseUrl(properties.getCurrencyRate().getBaseUrl())
                .requestFactory(new BufferingClientHttpRequestFactory(new SimpleClientHttpRequestFactory()))
                .requestInterceptor(new AdminTokenClientHttpRequestInterceptor(tokenHolder))
                .requestInterceptor(new LoggingRequestInterceptor())
                .build();
    }

    @Bean
    HttpServiceProxyFactory currateHttpServiceProxyFactory(RestClient currateRestClient) {
        RestClientAdapter restClientAdapter = RestClientAdapter.create(currateRestClient);
        return HttpServiceProxyFactory.builderFor(restClientAdapter).build();
    }

    @Bean
    RestClient paymentRestClient() {
        AppProperties.PaymentService props = properties.getPayment();

        return RestClient
                .builder()
                .observationRegistry(observationRegistry)
                .baseUrl(properties.getPayment().getBaseUrl())
                .requestFactory(new BufferingClientHttpRequestFactory(new SimpleClientHttpRequestFactory()))
                .requestInterceptor(new BasicAuthenticationInterceptor(props.getUser(), props.getPassword()))
                .requestInterceptor(new LoggingRequestInterceptor())
                .build();
    }

    @Bean
    HttpServiceProxyFactory paymentHttpServiceProxyFactory(RestClient paymentRestClient) {
        RestClientAdapter restClientAdapter = RestClientAdapter.create(paymentRestClient);
        return HttpServiceProxyFactory.builderFor(restClientAdapter)
                .customArgumentResolver(new PaymentMethodFilterArgumentResolver())
                .build();
    }

    @Bean
    PaymentApi paymentApi(HttpServiceProxyFactory paymentHttpServiceProxyFactory) {
        return paymentHttpServiceProxyFactory.createClient(PaymentApi.class);
    }

    @Bean
    PaymentMethodApi paymentMethodApi(HttpServiceProxyFactory paymentHttpServiceProxyFactory) {
        return paymentHttpServiceProxyFactory.createClient(PaymentMethodApi.class);
    }

    @Slf4j
    private static class LoggingRequestInterceptor implements ClientHttpRequestInterceptor {

        @Override
        public ClientHttpResponse intercept(HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
            log.info("---> {} {}", request.getMethod(), request.getURI());
            ClientHttpResponse response = execution.execute(request, body);
            log.info("<--- {} {}", response.getStatusCode(), new String(response.getBody().readAllBytes()));
            return response;
        }
    }
}
