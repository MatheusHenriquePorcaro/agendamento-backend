package br.com.marcai.marcai.mail;

import java.util.List;

/** Evento: "estes e-mails devem ser enviados assim que a transação gravar no banco". */
public record OutgoingEmails(List<EmailMessage> messages) {}
