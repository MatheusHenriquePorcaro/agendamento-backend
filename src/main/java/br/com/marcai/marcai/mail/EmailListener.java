package br.com.marcai.marcai.mail;

import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class EmailListener {

    private final EmailSender sender;

    public EmailListener(EmailSender sender) {
        this.sender = sender;
    }

    /** Só envia depois do COMMIT (se a transação falhar, nenhum e-mail sai). */
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onOutgoing(OutgoingEmails event) {
        event.messages().forEach(sender::send);
    }
}
