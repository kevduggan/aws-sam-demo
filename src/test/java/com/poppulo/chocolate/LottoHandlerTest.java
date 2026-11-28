package com.poppulo.chocolate;

import com.amazonaws.services.dynamodbv2.AbstractAmazonDynamoDB;
import com.amazonaws.services.dynamodbv2.document.DynamoDB;
import com.amazonaws.services.dynamodbv2.document.Item;
import com.amazonaws.services.dynamodbv2.model.AttributeValue;
import com.amazonaws.services.dynamodbv2.model.PutItemRequest;
import com.amazonaws.services.dynamodbv2.model.PutItemResult;
import com.amazonaws.services.dynamodbv2.model.QueryRequest;
import com.amazonaws.services.dynamodbv2.model.QueryResult;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;

public class LottoHandlerTest {

    private static final class FakeLottoTable extends AbstractAmazonDynamoDB {

        private final List<Map<String, AttributeValue>> rows = new ArrayList<>();
        private PutItemRequest lastPut;

        @Override
        public QueryResult query(QueryRequest request) {
            return new QueryResult().withItems(rows).withCount(rows.size());
        }

        @Override
        public PutItemResult putItem(PutItemRequest request) {
            lastPut = request;
            return new PutItemResult();
        }
    }

    private static APIGatewayProxyRequestEvent request(Map<String, String> queryStringParameters) {
        APIGatewayProxyRequestEvent request = new APIGatewayProxyRequestEvent();
        request.setQueryStringParameters(queryStringParameters);
        return request;
    }

    private static List<Map<String, AttributeValue>> ticketRow() {
        Map<String, AttributeValue> row = new HashMap<>();
        row.put("game", new AttributeValue("lotto"));
        row.put("ticketValue", new AttributeValue().withN("0.42"));
        row.put("ticketId", new AttributeValue("ticket-1"));
        return Collections.singletonList(row);
    }

    @Test
    public void getWinnerRejectsRequestWithoutQueryString() {
        APIGatewayProxyResponseEvent response =
                new GetWinnerHandler(new DynamoDB(new FakeLottoTable())).handleRequest(request(null), null);
        assertEquals(Integer.valueOf(400), response.getStatusCode());
    }

    @Test
    public void getWinnerRejectsRequestWithoutGameParameter() {
        APIGatewayProxyResponseEvent response = new GetWinnerHandler(new DynamoDB(new FakeLottoTable()))
                .handleRequest(request(Collections.singletonMap("other", "value")), null);
        assertEquals(Integer.valueOf(400), response.getStatusCode());
    }

    @Test
    public void getWinnerReturnsNotFoundWhenGameHasNoTickets() {
        APIGatewayProxyResponseEvent response =
                new GetWinnerHandler(new DynamoDB(new FakeLottoTable()))
                        .handleRequest(request(Collections.singletonMap("game", "new-game")), null);
        assertEquals(Integer.valueOf(404), response.getStatusCode());
    }

    @Test
    public void getWinnerReturnsTicketIdWhenGameHasTickets() {
        FakeLottoTable table = new FakeLottoTable();
        table.rows.addAll(ticketRow());
        APIGatewayProxyResponseEvent response = new GetWinnerHandler(new DynamoDB(table))
                .handleRequest(request(Collections.singletonMap("game", "lotto")), null);
        assertEquals(Integer.valueOf(201), response.getStatusCode());
        assertEquals("ticket-1", response.getBody());
    }

    @Test
    public void getTicketRejectsRequestWithoutQueryString() {
        APIGatewayProxyResponseEvent response =
                new GetTicketHandler(new DynamoDB(new FakeLottoTable())).handleRequest(request(null), null);
        assertEquals(Integer.valueOf(400), response.getStatusCode());
    }

    @Test
    public void getTicketRejectsRequestWithoutGameParameter() {
        APIGatewayProxyResponseEvent response = new GetTicketHandler(new DynamoDB(new FakeLottoTable()))
                .handleRequest(request(Collections.singletonMap("other", "value")), null);
        assertEquals(Integer.valueOf(400), response.getStatusCode());
    }

    @Test
    public void getTicketStoresTicketForRequestedGame() {
        FakeLottoTable table = new FakeLottoTable();
        APIGatewayProxyResponseEvent response = new GetTicketHandler(new DynamoDB(table))
                .handleRequest(request(Collections.singletonMap("game", "lotto")), null);
        assertEquals(Integer.valueOf(201), response.getStatusCode());
        assertEquals("lotto", table.lastPut.getItem().get("game").getS());
    }
}
