package app.model;

public class Service {
    public enum Protocol {
        MDNS, SSDP
    }

    private String type;
    private Protocol protocol;
    private String description;

    public Service(String type, Protocol protocol, String description) {
        this.type = type;
        this.protocol = protocol;
        this.description = description;
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public Protocol getProtocol() { return protocol; }
    public void setProtocol(Protocol protocol) { this.protocol = protocol; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
