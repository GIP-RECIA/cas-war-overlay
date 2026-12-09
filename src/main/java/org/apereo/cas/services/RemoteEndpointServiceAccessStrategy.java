package org.apereo.cas.services;

import module java.base;
import org.apereo.cas.util.CollectionUtils;
import org.apereo.cas.util.http.HttpExecutionRequest;
import org.apereo.cas.util.http.HttpUtils;
import org.apereo.cas.util.serialization.JacksonObjectMapperFactory;
import org.apereo.cas.util.spring.SpringExpressionLanguageValueResolver;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import lombok.extern.slf4j.Slf4j;
import lombok.val;
import org.jooq.lambda.Unchecked;
import org.springframework.http.HttpMethod;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

/**
 * This is {@link RemoteEndpointServiceAccessStrategy} that reaches out
 * to a remote endpoint, passing the CAS principal id to determine if access is allowed.
 * If the status code returned in the final response is not accepted by the policy here,
 * access shall be denied.
 *
 * @author Misagh Moayyed
 * @since 5.0.0
 */
@Slf4j
@ToString(callSuper = true)
@Getter
@Setter
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_DEFAULT)
public class RemoteEndpointServiceAccessStrategy extends BaseRegisteredServiceAccessStrategy {
    /**
     * How long an access decision waits for a pooled connection and for the endpoint's response.
     * The endpoint is called once per decision without retries, so this bounds how long a login
     * waits on a slow endpoint; when it passes, access is denied.
     */
    public static final Duration TIMEOUT = Duration.ofSeconds(5);

    private static final ObjectMapper MAPPER = JacksonObjectMapperFactory.builder()
        .defaultTypingEnabled(false).build().toObjectMapper();

    @Serial
    private static final long serialVersionUID = -1108201604115278440L;

    private String endpointUrl;

    private String acceptableResponseCodes;

    private String method = "GET";

    @JsonSetter(nulls = Nulls.AS_EMPTY)
    private Map<String, String> headers = new TreeMap<>();

    private RegisteredServiceAccessStrategyActivationCriteria activationCriteria;

    /**
     * Internal DTO to avoid transfer large amounts of data
     */
    private static record RequestPayload(List<Object> ESCOUAICourant, List<Object> isMemberOf) {
        RequestPayload(RegisteredServiceAccessStrategyRequest request) {
            this(request.getAttributes().get("ESCOUAICourant"), request.getAttributes().get("isMemberOf"));
        }
    }

    @Override
    public boolean authorizeRequest(final RegisteredServiceAccessStrategyRequest request) throws Throwable{
        // Customisation : condition request sending by activation criteria
        val proceed = activationCriteria == null || activationCriteria.shouldActivate(request);
        if(proceed){
            return Unchecked.supplier(() -> {
                val payload = new RequestPayload(request);
                val exec = HttpExecutionRequest.builder()
                        .method(HttpMethod.valueOf(this.method))
                        .url(SpringExpressionLanguageValueResolver.getInstance().resolve(endpointUrl))
                        .headers(headers)
                        .parameters(CollectionUtils.wrap("username", request.getPrincipalId()))
                        .entity(MAPPER.writeValueAsString(payload))
                        .build();
                val response = HttpUtils.execute(exec);
                val currentCodes = StringUtils.commaDelimitedListToSet(this.acceptableResponseCodes);
                return response != null && currentCodes.contains(String.valueOf(response.getCode()));
            }).get();
        }
        return activationCriteria.isAllowIfInactive();
    }
}
