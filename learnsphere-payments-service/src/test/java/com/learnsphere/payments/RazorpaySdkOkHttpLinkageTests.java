package com.learnsphere.payments;

import com.razorpay.RazorpayClient;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okio.Buffer;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * W8-18: razorpay-java 1.4.6 was compiled against OkHttp 3.x; the services now manage OkHttp 4.12.1
 * (GHSA-3cqm-mf7h-prrj) and org.json 20260814. This drives the SDK's own HTTP-building code — client
 * construction (OkHttpClient.Builder, HttpLoggingInterceptor, SSL socket factory), URL, JSON body and
 * request builders — without any network call, so a binary break shows up as NoSuchMethodError here
 * instead of at checkout time.
 */
class RazorpaySdkOkHttpLinkageTests {

    private static Method apiUtils(String name, Class<?>... types) throws Exception {
        Method m = Class.forName("com.razorpay.ApiUtils").getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m;
    }

    @Test
    void theSdkBuildsItsHttpClientOnTheManagedOkHttp() {
        assertThatCode(() -> new RazorpayClient("rzp_test_linkage", "linkage-secret")).doesNotThrowAnyException();
        assertThatCode(() -> new RazorpayClient("rzp_test_linkage", "linkage-secret", true)).doesNotThrowAnyException();
    }

    @Test
    void theSdkBuildsAnOrderRequestOnTheManagedOkHttp() throws Exception {
        new RazorpayClient("rzp_test_linkage", "linkage-secret");

        HttpUrl.Builder url = (HttpUrl.Builder) apiUtils("getAPIBuilder", String.class, String.class).invoke(null, "v1", "orders");
        String orderUrl = url.build().toString();
        assertThat(orderUrl).isEqualTo("https://api.razorpay.com/v1/orders");

        JSONObject order = new JSONObject().put("amount", 49_900).put("currency", "INR").put("receipt", "rcpt_linkage");
        RequestBody body = RequestBody.create(MediaType.parse("application/json; charset=utf-8"), order.toString());
        Request request = (Request) apiUtils("createRequest", String.class, String.class, RequestBody.class, String.class)
                .invoke(null, "POST", orderUrl, body, null);

        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.url().toString()).isEqualTo(orderUrl);
        Buffer sent = new Buffer();
        request.body().writeTo(sent);
        assertThat(new JSONObject(sent.readUtf8()).getInt("amount")).isEqualTo(49_900);
    }
}
