package br.com.marcai.marcai.mail;

import org.springframework.web.util.HtmlUtils;

/** Textos dos e-mails. Todo dado vindo do usuário passa por escape (evita injeção de HTML). */
public final class EmailTemplates {

    private EmailTemplates() {}

    private static String e(String s) { return HtmlUtils.htmlEscape(s == null ? "" : s); }

    private static String wrap(String title, String body) {
        return "<div style=\"font-family:Arial,sans-serif;max-width:520px;margin:auto;color:#1f2937\">"
                + "<h2 style=\"color:#4f46e5\">" + e(title) + "</h2>" + body
                + "<p style=\"color:#9ca3af;font-size:12px;margin-top:32px\">Mensagem automática, não responda.</p></div>";
    }

    public static EmailMessage bookingForCustomer(String to, String customerName, String business,
                                                  String service, String professional, String when) {
        return new EmailMessage(to, "Agendamento confirmado - " + business, wrap("Agendamento confirmado",
                "<p>Olá, " + e(customerName) + "! Seu horário está reservado.</p>"
                + "<p><b>Local:</b> " + e(business) + "<br><b>Serviço:</b> " + e(service)
                + "<br><b>Profissional:</b> " + e(professional) + "<br><b>Quando:</b> " + e(when) + "</p>"
                + "<p>Precisa remarcar? Fale diretamente com o estabelecimento.</p>"));
    }

    public static EmailMessage bookingForOwner(String to, String customerName, String customerEmail,
                                               String customerPhone, String service, String professional, String when) {
        return new EmailMessage(to, "Novo agendamento: " + customerName, wrap("Novo agendamento",
                "<p><b>Cliente:</b> " + e(customerName) + " (" + e(customerEmail) + ", " + e(customerPhone) + ")"
                + "<br><b>Serviço:</b> " + e(service) + "<br><b>Profissional:</b> " + e(professional)
                + "<br><b>Quando:</b> " + e(when) + "</p>"));
    }

    public static EmailMessage cancelledForCustomer(String to, String customerName, String business, String when) {
        return new EmailMessage(to, "Agendamento cancelado - " + business, wrap("Agendamento cancelado",
                "<p>Olá, " + e(customerName) + ". Seu horário de <b>" + e(when) + "</b> em "
                + e(business) + " foi cancelado pelo estabelecimento.</p>"));
    }

    public static EmailMessage passwordReset(String to, String name, String link) {
        return new EmailMessage(to, "Redefinição de senha", wrap("Redefinir senha",
                "<p>Olá, " + e(name) + ". Recebemos um pedido para redefinir sua senha.</p>"
                + "<p><a href=\"" + e(link) + "\" style=\"background:#4f46e5;color:#fff;padding:12px 20px;"
                + "border-radius:8px;text-decoration:none\">Criar nova senha</a></p>"
                + "<p>O link vale por 60 minutos. Se não foi você, ignore este e-mail: sua senha continua a mesma.</p>"));
    }
}
