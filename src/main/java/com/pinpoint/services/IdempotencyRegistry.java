package com.pinpoint.services;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Process-local duplicate protection. A real deployment needs durable transactional storage. */
@Component
public class IdempotencyRegistry {
    private final Map<Key, Entry> completed = new HashMap<>();

    @SuppressWarnings("unchecked")
    public synchronized <T> T execute(String operation, String requestKey, Object arguments, Supplier<T> action) {
        if (requestKey == null || requestKey.isBlank() || requestKey.length() > 128) {
            throw new OperationException(HttpStatus.BAD_REQUEST,
                    "Supply an Idempotency-Key header containing 1-128 characters.");
        }
        var key = new Key(operation, requestKey);
        var previous = completed.get(key);
        if (previous != null) {
            if (!previous.arguments().equals(arguments)) {
                throw new OperationException(HttpStatus.CONFLICT,
                        "This Idempotency-Key was already used for different operation arguments.");
            }
            return (T) previous.result();
        }
        T result = action.get();
        completed.put(key, new Entry(arguments, result));
        return result;
    }

    private record Key(String operation, String requestKey) { }
    private record Entry(Object arguments, Object result) { }
}
