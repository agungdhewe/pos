package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "terminal")
public class TerminalEntity {

    @Id
    @Column(name = "terminal_id")
    private Short terminalId;

    @Column(name = "terminal_code", nullable = false, unique = true, length = 20)
    private String terminalCode;

    @Column(name = "site_id", nullable = false)
    private Integer siteId;

    @Column(name = "terminal_name", nullable = false, length = 100)
    private String terminalName;

    @Column(name = "is_active", nullable = false)
    private Boolean isActive = true;

    public Short getTerminalId() { return terminalId; }
    public void setTerminalId(Short terminalId) { this.terminalId = terminalId; }
    public String getTerminalCode() { return terminalCode; }
    public void setTerminalCode(String terminalCode) { this.terminalCode = terminalCode; }
    public Integer getSiteId() { return siteId; }
    public void setSiteId(Integer siteId) { this.siteId = siteId; }
    public String getTerminalName() { return terminalName; }
    public void setTerminalName(String terminalName) { this.terminalName = terminalName; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
}
