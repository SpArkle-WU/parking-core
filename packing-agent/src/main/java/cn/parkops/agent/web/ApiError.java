package cn.parkops.agent.web;

import java.time.Instant;

public record ApiError(int status, String message, Instant time) {
}
