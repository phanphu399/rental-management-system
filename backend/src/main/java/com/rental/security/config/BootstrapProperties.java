package com.rental.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Optional bootstrap LANDLORD account created on first startup. */
@Component
@ConfigurationProperties(prefix = "app.bootstrap")
public class BootstrapProperties {

    private String landlordEmail = "";
    private String landlordPassword = "";

    public String getLandlordEmail() {
        return landlordEmail;
    }

    public void setLandlordEmail(String landlordEmail) {
        this.landlordEmail = landlordEmail;
    }

    public String getLandlordPassword() {
        return landlordPassword;
    }

    public void setLandlordPassword(String landlordPassword) {
        this.landlordPassword = landlordPassword;
    }
}
