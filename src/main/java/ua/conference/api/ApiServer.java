package ua.conference.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.DispatcherType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.eclipse.jetty.ee10.servlet.FilterHolder;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.eclipse.jetty.server.ServerConnector;
import ua.conference.json.ObjectMapperFactory;
import ua.conference.repository.EventRepository;
import ua.conference.repository.VenueRepository;

import java.util.EnumSet;
import java.util.Objects;

public final class ApiServer {
    private final Server server;
    private final ServerConnector connector;
    private final ValidatorFactory validatorFactory;

    public ApiServer(int port, EventRepository events, VenueRepository venues) {
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("Port must be between 0 and 65535");
        }
        Objects.requireNonNull(events, "Event repository must not be null");
        Objects.requireNonNull(venues, "Venue repository must not be null");

        server = new Server();
        connector = new ServerConnector(server);
        connector.setPort(port);
        server.addConnector(connector);
        server.setStopAtShutdown(false);

        validatorFactory = Validation.buildDefaultValidatorFactory();
        Validator validator = validatorFactory.getValidator();
        ObjectMapper mapper = ObjectMapperFactory.createJsonMapper();
        JsonSupport json = new JsonSupport(mapper, validator);

        ServletContextHandler context = new ServletContextHandler();
        context.setContextPath("/");
        context.addFilter(new FilterHolder(new LoggingFilter()), "/*",
                EnumSet.of(DispatcherType.REQUEST));
        context.addFilter(new FilterHolder(new ErrorHandlingFilter(json)), "/*",
                EnumSet.of(DispatcherType.REQUEST));
        context.addServlet(new ServletHolder(new VenueServlet(venues, json)), "/api/venues/*");
        context.addServlet(new ServletHolder(new EventServlet(events, json)), "/api/events/*");
        context.addServlet(new ServletHolder(new NotFoundServlet()), "/*");
        server.setHandler(context);
    }

    public void start() throws Exception {
        server.start();
    }

    public void stop() throws Exception {
        try {
            server.stop();
        } finally {
            validatorFactory.close();
        }
    }

    public int port() {
        return connector.getLocalPort();
    }
}
