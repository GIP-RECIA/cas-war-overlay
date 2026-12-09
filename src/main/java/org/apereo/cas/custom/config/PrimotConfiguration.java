package org.apereo.cas.custom.config;

import org.apereo.cas.support.pac4j.authentication.clients.DelegatedClientFactoryCustomizer;

import org.pac4j.cas.client.CasClient;
import org.pac4j.cas.config.CasProtocol;
import org.pac4j.core.client.Client;

import org.springframework.context.annotation.Bean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.apereo.cas.configuration.CasConfigurationProperties;
import org.apereo.cas.custom.classes.CustomCas20ServiceTicketValidator;

import javax.net.ssl.HttpsURLConnection;
import java.net.HttpURLConnection;

@AutoConfiguration
@EnableConfigurationProperties(CasConfigurationProperties.class)
public class PrimotConfiguration {

    @Bean
    public DelegatedClientFactoryCustomizer<Client> customCasClientCustomizer() {

        return client -> {
            if (!(client instanceof CasClient casClient)) {
                return;
            }

            // On cible uniquement le guichet Primot
            if (!"primot".equals(casClient.getName())) {
                return;
            }

            var configuration = casClient.getConfiguration();
            if (configuration.getProtocol() != CasProtocol.CAS20) {
                return;
            }

            var validator = new CustomCas20ServiceTicketValidator(configuration.getPrefixUrl());

            // Reprendre les paramètres du validateur standard
            validator.setEncoding(configuration.getEncoding());
            validator.setRenew(configuration.isRenew());

            // Conserver la configuration SSL de CAS
            validator.setURLConnectionFactory(connection -> {
                if (connection instanceof HttpsURLConnection https) {
                    if (configuration.getSslSocketFactory() != null) {
                        https.setSSLSocketFactory(configuration.getSslSocketFactory());
                    }
                    if (configuration.getHostnameVerifier() != null) {
                        https.setHostnameVerifier(configuration.getHostnameVerifier());
                    }
                }
                return (HttpURLConnection) connection;
            });

            // Injecter notre validateur
            configuration.setDefaultTicketValidator(validator);
        };
    }
}