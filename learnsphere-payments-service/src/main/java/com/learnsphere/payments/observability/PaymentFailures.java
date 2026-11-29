package com.learnsphere.payments.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * W8-08: one place that records a payment failure — the {@code learnsphere.payment.failures}
 * counter tagged by stage, and one {@code payment_failure} log line with stage, order id, payment id
 * and reason (the trace id is added from the MDC by the JSON encoder). See
 * {@code Docs/runbooks/failed-payment.md}.
 */
@Component
public class PaymentFailures {

    /** Stages, in checkout order. */
    public static final String CREATE_ORDER = "create_order";
    public static final String VERIFY_CONFIG = "verify_config";
    public static final String VERIFY_SIGNATURE = "verify_signature";
    public static final String ENROLL = "enroll";
    public static final String GATEWAY_FAILED = "gateway_failed";
    public static final String WEBHOOK_SIGNATURE = "webhook_signature";
    public static final String WEBHOOK_ERROR = "webhook_error";

    private static final Logger log = LoggerFactory.getLogger("payment.failures");

    private final MeterRegistry registry;

    public PaymentFailures(MeterRegistry registry) {
        this.registry = registry;
        for (String stage : new String[]{CREATE_ORDER, VERIFY_CONFIG, VERIFY_SIGNATURE, ENROLL, GATEWAY_FAILED,
                WEBHOOK_SIGNATURE, WEBHOOK_ERROR}) {
            counter(stage); // register at 0 so dashboards and alerts see every series
        }
    }

    public void record(String stage, String orderId, String paymentId, String reason) {
        counter(stage).increment();
        log.warn("payment_failure stage={} order_id={} payment_id={} reason={}",
                stage, orNone(orderId), orNone(paymentId), orNone(reason));
    }

    private Counter counter(String stage) {
        return Counter.builder("learnsphere.payment.failures")
                .description("Payment failures by checkout stage")
                .tag("stage", stage)
                .register(registry);
    }

    private static String orNone(String value) {
        return value == null || value.isBlank() ? "-" : value.replaceAll("[\r\n]", " ");
    }
}
