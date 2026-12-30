package com.example.theotokos;

import androidx.annotation.Keep;
import java.io.Serializable;
import java.util.List;

@Keep
public class User implements Serializable {
    private String fullName;
    private String phoneNumber;
    private String birthdate;
    private String gender;
    private String address;
    private String church;
    private String churchId;
    private String level;
    private String stageId;
    private String avatarPath;
    private String studentId;
    private Degree degree;
    public String code;
    private boolean admin;
    private boolean servant;
    private String accountRole;
    private boolean canManageAttendance;
    private List<String> assignedStages;
    private boolean active;
    private List<String> attendance;

    public User() {
    }

    public User(String fullName, String phoneNumber, String birthdate, String gender, String address, String church, String level, Degree degree, boolean admin, List<String> attendance) {
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
        this.birthdate = birthdate;
        this.gender = gender;
        this.address = address;
        this.church = church;
        this.level = level;
        this.degree = degree;
        this.admin = admin;
        this.attendance = attendance;
    }

    public boolean isAdmin() {
        return admin;
    }

    public void setAdmin(boolean admin) {
        this.admin = admin;
    }

    public boolean isServant() { return servant; }
    public void setServant(boolean servant) { this.servant = servant; }

    /** True when the staff-access RPC exposes at least one stage for roster access. */
    public boolean canViewStudents() {
        return admin || (assignedStages != null && !assignedStages.isEmpty());
    }

    public String getAccountRole() { return accountRole; }
    public void setAccountRole(String accountRole) { this.accountRole = accountRole; }

    public boolean canManageAttendance() { return canManageAttendance; }
    public void setCanManageAttendance(boolean canManageAttendance) { this.canManageAttendance = canManageAttendance; }

    public List<String> getAssignedStages() { return assignedStages; }
    public void setAssignedStages(List<String> assignedStages) { this.assignedStages = assignedStages; }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public void setPhoneNumber(String phoneNumber) {
        this.phoneNumber = phoneNumber;
    }

    public String getBirthdate() {
        return birthdate;
    }

    public void setBirthdate(String birthdate) {
        this.birthdate = birthdate;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public String getChurch() {
        return church;
    }

    public void setChurch(String church) {
        this.church = church;
    }

    public String getChurchId() { return churchId; }

    public void setChurchId(String churchId) { this.churchId = churchId; }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getStageId() { return stageId; }

    public void setStageId(String stageId) { this.stageId = stageId; }

    public String getStudentId() { return studentId; }
    public void setStudentId(String studentId) { this.studentId = studentId; }

    public String getAvatarPath() { return avatarPath; }

    public void setAvatarPath(String avatarPath) { this.avatarPath = avatarPath; }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public Degree getDegree() { return degree; }
    public void setDegree(Degree degree) {
        this.degree = degree;
    }

    public boolean isActive() {
        return active;
    }
    public void setActive(boolean active) {
        this.active = active;
    }

    public List<String> getAttendance() {
        return attendance;
    }

    public void setAttendance(List<String> attendance) {
        this.attendance = attendance;
    }
}
