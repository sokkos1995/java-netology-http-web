package ru.netology;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

class Request {
    private final String method;
    private String path;
    private final Map<String, String> headers;
    private final Map<String, String> queryParams;
    private String body;

    public Request(String method, String path) {
        this.method = method;
        this.path = path;
        this.headers = new HashMap<>();
        this.queryParams = new HashMap<>();
    }

    public String getMethod() { return method; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public void addHeader(String name, String value) {
        headers.put(name, value);
    }

    public String getHeader(String name) {
        return headers.get(name);
    }

    public Map<String, String> getHeaders() {
        return Collections.unmodifiableMap(headers);
    }

    public void addQueryParam(String name, String value) {
        queryParams.put(name, value);
    }

    public String getQueryParam(String name) {
        return queryParams.get(name);
    }

    public Map<String, String> getQueryParams() {
        return Collections.unmodifiableMap(queryParams);
    }

    @Override
    public String toString() {
        return "Request{" +
                "method='" + method + '\'' +
                ", path='" + path + '\'' +
                ", headers=" + headers +
                ", queryParams=" + queryParams +
                ", body='" + body + '\'' +
                '}';
    }
}