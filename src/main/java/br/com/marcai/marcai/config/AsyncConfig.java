package br.com.marcai.marcai.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Permite enviar e-mails em segundo plano, sem atrasar a resposta da API. */
@Configuration
@EnableAsync
public class AsyncConfig {}
