package com.poppulo.chocolate;

import com.amazonaws.services.dynamodbv2.AmazonDynamoDBClientBuilder;
import com.amazonaws.services.dynamodbv2.document.DynamoDB;
import com.amazonaws.services.dynamodbv2.document.Item;
import com.amazonaws.services.dynamodbv2.document.spec.QuerySpec;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.amazonaws.xray.AWSXRay;
import com.amazonaws.xray.handlers.TracingHandler;

import java.util.Iterator;
import java.util.Map;

public class GetWinnerHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private final DynamoDB dynamoDb;

    public GetWinnerHandler() {
        this(new DynamoDB(AmazonDynamoDBClientBuilder
                .standard()
                .withRegion("eu-west-1")
                .withRequestHandlers(new TracingHandler(AWSXRay.getGlobalRecorder()))
                .build()));
    }

    GetWinnerHandler(DynamoDB dynamoDb) {
        this.dynamoDb = dynamoDb;
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent requestEvent, Context context) {
        Map<String, String> queryStringParameters = requestEvent.getQueryStringParameters();
        String game = queryStringParameters == null ? null : queryStringParameters.get("game");
        if (game == null || game.isEmpty()) {
            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(400)
                    .withBody("Missing required query string parameter: game");
        }
        QuerySpec query = new QuerySpec().withHashKey("game", game).withMaxResultSize(1);
        Iterator<Item> tickets = dynamoDb.getTable("lotto").query(query).iterator();
        if (!tickets.hasNext()) {
            return new APIGatewayProxyResponseEvent()
                    .withStatusCode(404)
                    .withBody("No tickets for game: " + game);
        }
        String winner = tickets.next().getString("ticketId");
        APIGatewayProxyResponseEvent responseEvent = new APIGatewayProxyResponseEvent()
                .withStatusCode(201)
                .withBody(winner);
        return responseEvent;
    }
}
