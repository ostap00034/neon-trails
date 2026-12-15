package edu.lab18;

import java.io.IOException;
import java.net.Socket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;

final class Transport {
    static final String DEFAULT_HOST = "game.ostap.site";

    static String clientHost(String[] args) {
        return args.length == 0 ? DEFAULT_HOST : args[0];
    }

    static boolean local(String host) {
        return "127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host) || "::1".equals(host);
    }

    static String api(String host) {
        if (!host.matches("[A-Za-z0-9.-]+") && !"::1".equals(host))
            throw new IllegalArgumentException("Нужно имя сервера или IPv4");
        return (local(host) ? "http://" : "https://") + ("::1".equals(host) ? "[::1]" : host) + ":8118";
    }

    static Socket secure(Socket socket, String host, int port) throws IOException {
        if (local(host)) return socket;
        var factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        var tls = (SSLSocket) factory.createSocket(socket, host, port, true);
        var parameters = tls.getSSLParameters();
        parameters.setEndpointIdentificationAlgorithm("HTTPS");
        parameters.setProtocols(new String[]{"TLSv1.3", "TLSv1.2"});
        tls.setSSLParameters(parameters);
        tls.setSoTimeout(6000);
        tls.startHandshake();
        tls.setSoTimeout(0);
        return tls;
    }
}
