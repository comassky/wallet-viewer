package com.comassky.wallet.web;

import com.comassky.wallet.electrum.ElectrumClient;
import com.comassky.wallet.model.ElectrumServerDto;
import com.comassky.wallet.model.TransactionDetailsDto;
import com.comassky.wallet.service.TransactionDetailsService;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.smallrye.mutiny.Uni;
import io.vertx.core.json.JsonObject;
import org.junit.jupiter.api.Test;

import static com.comassky.wallet.support.TestFields.setField;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

class WalletResourceTest {
    @Test
    void serverEndpointReadsUninitializedTransportWithoutAnyRpc() {
        WalletResource resource = new WalletResource();
        resource.electrum = new ElectrumClient() {
            @Override public Uni<JsonObject> call(String method, Object... params) {
                throw new AssertionError("Metadata endpoint must never send an RPC");
            }
        };
        setField(ElectrumClient.class, resource.electrum, "host", "configured-host");
        setField(ElectrumClient.class, resource.electrum, "port", 50002);
        setField(ElectrumClient.class, resource.electrum, "ssl", true);
        ElectrumServerDto expected = new ElectrumServerDto("configured-host", 50002, true, false, null, null, null);
        for (int i = 0; i < 10; i++) assertEquals(expected, resource.server());
    }

    @Test
    void unknownMetadataIsSerializedAsExplicitNullEvenWhenMapperOmitsNulls() throws Exception {
        ObjectMapper mapper = JsonMapper.builder()
                .changeDefaultPropertyInclusion(inclusion -> inclusion.withValueInclusion(JsonInclude.Include.NON_NULL))
                .build();
        record UnannotatedMetadata(String value) {}
        assertFalse(mapper.readTree(mapper.writeValueAsString(new UnannotatedMetadata(null))).has("value"));
        var tree = mapper.readTree(mapper.writeValueAsString(
                new ElectrumServerDto("host", 50002, true, false, null, null, null)));
        assertEquals(7, tree.size());
        assertEquals(true, tree.has("serverVersion") && tree.get("serverVersion").isNull());
        assertEquals(true, tree.has("protocolVersion") && tree.get("protocolVersion").isNull());
        assertEquals(true, tree.has("blockHeight") && tree.get("blockHeight").isNull());
    }

    @Test
    void transactionDetailsDelegateToTheDetailsService() {
        WalletResource resource = new WalletResource();
        Uni<TransactionDetailsDto> response = Uni.createFrom().nullItem();
        resource.transactionDetails = new TransactionDetailsService() {
            @Override public Uni<TransactionDetailsDto> details(String txid) {
                assertEquals("requested-id", txid);
                return response;
            }
        };
        assertSame(response, resource.transactionDetails("requested-id"));
    }

}