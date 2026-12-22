package com.order_processing_system.utility;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.*;

public class ConcurrentOrderTest {

    public static void main(String[] args) throws Exception {

        String url = "http://localhost:8082/api/orders";

        String json = """
                {
                  "items": [
                    {
                      "productId": 2,
                      "quantity": 1
                    }
                  ]
                }
                """;

        HttpClient client = HttpClient.newHttpClient();

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch start = new CountDownLatch(1);

        Callable<Void> task = () -> {

            start.await();

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .header("Idempotency-Key", "race-test-001")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response =
                    client.send(
                            request,
                            HttpResponse.BodyHandlers.ofString()
                    );

            System.out.println(
                    "Status: " + response.statusCode()
            );

            System.out.println(
                    "Response: " + response.body()
            );

            return null;
        };

        try {
            Future<Void> first = executor.submit(task);
            Future<Void> second = executor.submit(task);

            // Release both requests at almost the same time
            start.countDown();

            first.get();
            second.get();

        } finally {
            executor.shutdown();
        }
    }
}