package com.pinpoint.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class OperationProposalClient {
    private final RestClient client;
    public OperationProposalClient(RestClient.Builder builder,
            @Value("${pinpoint.services.proposals.base-url}") URI baseUrl,
            @Value("${pinpoint.services.proposals.read-timeout}") Duration timeout) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(timeout);
        client = builder.baseUrl(baseUrl.toString()).requestFactory(factory).build();
    }

    public StoredOperationProposal get(UUID id) {
        try {
            var proposal = client.get().uri("/api/v1/operation-proposals/{id}", id).retrieve().body(StoredOperationProposal.class);
            if (proposal == null || !id.equals(proposal.proposalId()))
                throw new OperationException(HttpStatus.BAD_GATEWAY, "The proposal service returned an invalid proposal.");
            return proposal;
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().value() == 404 || exception.getStatusCode().value() == 410)
                throw new OperationException(HttpStatus.GONE, "The proposal expired or was canceled. Request a new proposal.");
            throw new OperationException(HttpStatus.BAD_GATEWAY, "The proposal service could not return the approved proposal.");
        } catch (RestClientException exception) {
            throw new OperationException(HttpStatus.SERVICE_UNAVAILABLE, "The proposal service could not be reached. Retry confirmation.");
        }
    }
}
