package com.relay.backend.run.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record CreateRunRequest(
        JsonNode input
) {
}