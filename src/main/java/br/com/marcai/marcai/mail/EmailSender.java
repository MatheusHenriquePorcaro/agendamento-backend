package br.com.marcai.marcai.mail;

import br.com.marcai.marcai.config.AppProperties;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Envia e-mail pela API do Resend. Sem chave configurada, apenas escreve no log (útil em desenvolvimento). */
@Service
public class EmailSender {

    private static final Logger log = LoggerFactory.getLogger(EmailSender.class);

    private final AppProperties.Mail mail;
    private final RestClient http = RestClient.builder().baseUrl("https://api.resend.com").build();

    public EmailSender(AppProperties props) {
        this.mail = props.mail();
    }

    public void send(EmailMessage m) {
        if (mail.apiKey() == null || mail.apiKey().isBlank()) {
            log.info("[E-MAIL MODO DEV] para={} assunto={}\n{}", m.to(), m.subject(), m.html());
            return;
        }
        try {
            http.post()
                    .uri("/emails")
                    .header("Authorization", "Bearer " + mail.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("from", mail.from(), "to", List.of(m.to()),
                                 "subject", m.subject(), "html", m.html()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // e-mail falhar nunca deve derrubar um agendamento
            log.error("Falha ao enviar e-mail para {}", m.to(), e);
        }
    }
}
