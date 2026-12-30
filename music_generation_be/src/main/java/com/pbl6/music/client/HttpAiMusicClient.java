package com.pbl6.music.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

@Component
public class HttpAiMusicClient implements AiMusicClient {

    private static final String FAILED = "The music service is not available, please try again later";

    private final RestClient restClient;

    public HttpAiMusicClient(@Value("${app.ai.base-url}") String baseUrl,
                             @Value("${app.ai.api-key}") String apiKey,
                             @Value("${app.ai.timeout}") Duration timeout) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(timeout);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("X-API-Key", apiKey)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public String generateMonotone(String username) {
        return generate("/roll-gen-melody-without-midi-monotone", form("username", username));
    }

    @Override
    public String generateMonotoneFromMidi(String username, String midiName, byte[] midiContent) {
        MultiValueMap<String, Object> form = form("username", username);
        form.add("file", midiPart(midiName, midiContent));
        return generate("/roll-gen-melody-with-midi-monotone", form);
    }

    @Override
    public String generateMultitone() {
        return generate("/hoang-gen-melody-without-midi-multitone", null);
    }

    @Override
    public String generateMultitoneFromMidi(String midiName, byte[] midiContent) {
        return generate("/nhan-gen-melody-with-midi-multitone", form("file", midiPart(midiName, midiContent)));
    }

    @Override
    public byte[] download(String fileName) {
        try {
            return restClient.get().uri("/results/{fileName}", fileName).retrieve().body(byte[].class);
        } catch (RestClientException e) {
            throw new AiServiceException(FAILED, e instanceof HttpClientErrorException.NotFound, e);
        }
    }

    /** @param form null for an endpoint without parameters */
    private String generate(String path, MultiValueMap<String, Object> form) {
        try {
            RestClient.RequestBodySpec request = restClient.post().uri(path);
            if (form != null) {
                request.contentType(MediaType.MULTIPART_FORM_DATA).body(form);
            }
            GeneratedFile result = request.retrieve().body(GeneratedFile.class);
            if (result == null || result.filename() == null) {
                throw new AiServiceException(FAILED, false, null);
            }
            return result.filename();
        } catch (HttpClientErrorException.UnprocessableEntity e) {
            throw new AiServiceException("This MIDI file cannot be used, please try another one", false, e);
        } catch (RestClientException e) {
            throw new AiServiceException(FAILED, false, e);
        }
    }

    private static MultiValueMap<String, Object> form(String name, Object value) {
        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add(name, value);
        return form;
    }

    private static ByteArrayResource midiPart(String name, byte[] content) {
        String safeName = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return new ByteArrayResource(content) {
            @Override
            public String getFilename() {
                return safeName;
            }
        };
    }

    private record GeneratedFile(String filename) {
    }
}
