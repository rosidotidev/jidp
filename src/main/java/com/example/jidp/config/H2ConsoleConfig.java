package com.example.jidp.config;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Makes the H2 console open with jidp's own database already filled in on its
 * login form (JDBC URL and user name from {@code spring.datasource.*}), instead
 * of H2's generic {@code jdbc:h2:mem:...} default.
 * <p>
 * The H2 console keeps its saved connection settings in a file named
 * {@code .h2.server.properties}; jidp keeps it in the {@code ./data} folder,
 * next to the database, and writes it at every start.
 */
@Configuration
public class H2ConsoleConfig {

	private static final String H2_CONSOLE_SERVLET = "org.h2.server.web.JakartaWebServlet";

	@Bean
	static BeanPostProcessor h2ConsoleSettings(Environment environment) {
		return new BeanPostProcessor() {
			@Override
			public Object postProcessBeforeInitialization(Object bean, String beanName) {
				if (bean instanceof ServletRegistrationBean<?> registration && registration.getServlet() != null
						&& H2_CONSOLE_SERVLET.equals(registration.getServlet().getClass().getName())) {
					Path dir = Path.of(environment.getProperty("jidp.h2-console.settings-dir", "./data"))
						.toAbsolutePath().normalize();
					writeSettings(dir, environment.getProperty("spring.datasource.url"),
							environment.getProperty("spring.datasource.username", "sa"));
					registration.addInitParameter("properties", dir.toString());
				}
				return bean;
			}
		};
	}

	/** One saved setting, named "jidp", so it is the one the login form shows. */
	static void writeSettings(Path dir, String url, String user) {
		String setting = String.join("|", "jidp", "org.h2.Driver", url, user);
		try {
			Files.createDirectories(dir);
			Files.writeString(dir.resolve(".h2.server.properties"),
					"# Written by jidp at every start: the H2 console login form shows this database.\n"
							+ "0=" + escape(setting) + "\n"
							+ "webAllowOthers=false\n",
					StandardCharsets.ISO_8859_1);
		}
		catch (IOException ex) {
			throw new UncheckedIOException("Cannot write the H2 console settings in " + dir, ex);
		}
	}

	/** Escapes the characters that java.util.Properties reads specially. */
	private static String escape(String value) {
		return value.replace("\\", "\\\\").replace(":", "\\:").replace("=", "\\=");
	}
}
