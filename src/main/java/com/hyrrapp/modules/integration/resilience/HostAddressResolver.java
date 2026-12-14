package com.hyrrapp.modules.integration.resilience;

import java.net.InetAddress;
import java.net.UnknownHostException;

/** DNS boundary for outbound destination validation. */
@FunctionalInterface
public interface HostAddressResolver {
    InetAddress[] resolve(String host) throws UnknownHostException;
}
