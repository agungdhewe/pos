package pos.admin.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "role")
public class RoleEntity {

    @Id
    @Column(name = "role_id")
    private Short roleId;

    @Column(name = "role_code", nullable = false, unique = true, length = 20)
    private String roleCode;

    @Column(name = "role_name", nullable = false, length = 50)
    private String roleName;

    @Column(name = "allow_web_login", nullable = false)
    private Boolean allowWebLogin = false;

    @Column(name = "allow_view_item_cost", nullable = false)
    private Boolean allowViewItemCost = false;

    public Short getRoleId() { return roleId; }
    public void setRoleId(Short roleId) { this.roleId = roleId; }
    public String getRoleCode() { return roleCode; }
    public void setRoleCode(String roleCode) { this.roleCode = roleCode; }
    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }
    public Boolean getAllowWebLogin() { return allowWebLogin; }
    public void setAllowWebLogin(Boolean allowWebLogin) { this.allowWebLogin = allowWebLogin; }
    public Boolean getAllowViewItemCost() { return allowViewItemCost; }
    public void setAllowViewItemCost(Boolean allowViewItemCost) { this.allowViewItemCost = allowViewItemCost; }
}
