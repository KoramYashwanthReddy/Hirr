package com.hyrrapp.modules.webhook.security;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.Locale;

@Component
public class WebhookDestinationValidator {
    private final boolean allowHttp;
    private final OutboundNetworkSecurityService outboundSecurityService;

    public WebhookDestinationValidator(@Value("${hyrrapp.webhooks.allow-http:false}") boolean allowHttp) {
        this(allowHttp, new OutboundNetworkSecurityService(allowHttp));
    }

    @org.springframework.beans.factory.annotation.Autowired
    public WebhookDestinationValidator(
            @Value("${hyrrapp.webhooks.allow-http:false}") boolean allowHttp,
            OutboundNetworkSecurityService outboundSecurityService) {
        this.allowHttp = allowHttp;
        this.outboundSecurityService = outboundSecurityService != null ? outboundSecurityService : new OutboundNetworkSecurityService(allowHttp);
    }

    public void validate(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            throw new BusinessException("Webhook URL is malformed");
        }
        final URI uri;
        try {
            uri = URI.create(rawUrl.trim());
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("Webhook URL is malformed");
        }

        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!("https".equals(scheme) || (allowHttp && "http".equals(scheme)))) {
            throw new BusinessException("Webhook URL must use HTTPS");
        }
        if (uri.getUserInfo() != null || uri.getHost() == null || uri.getHost().isBlank()
                || uri.getRawQuery() != null || uri.getRawFragment() != null) {
            throw new BusinessException("Webhook URL must contain only a public destination and path");
        }

        // Delegate comprehensive hostname, IPv4, IPv6, loopback, and cloud metadata checks
        try {
            outboundSecurityService.validateDestination(uri, null, "webhook");
        } catch (BusinessException be) {
            String msg = be.getMessage();
            if (msg.contains("not publicly routable") || msg.contains("prohibited metadata") || msg.contains("prohibited local")) {
                throw new BusinessException("Webhook destination is not publicly routable");
            }
            if (msg.contains("cannot be resolved") || msg.contains("could not be resolved")) {
                throw new BusinessException("Webhook destination hostname cannot be resolved");
            }
            if (msg.contains("prohibited") || msg.contains("internal") || msg.contains("private")) {
                throw new BusinessException("Webhook destination resolves to a private or reserved address");
            }
            throw be;
        }
    }
}
