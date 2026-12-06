package com.arogya.rural.dto.request;
import jakarta.validation.constraints.*;
import lombok.*;
@Getter @Setter
public class ProfileUpdateRequest {
    @NotBlank @Size(max=255) private String name;
    @Pattern(regexp="en|hi|mr") private String preferredLanguage;
    @Min(0) @Max(130) private Integer age;
    @Size(max=30) private String gender;
    @Size(max=30) private String phone;
    @Size(max=255) private String address;
    @Size(max=10) private String bloodGroup;
    @Size(max=80) private String state;
    @Size(max=80) private String district;
    @Size(max=80) private String taluka;
    @Size(max=80) private String village;
    @Size(max=500) private String allergies;
    @com.fasterxml.jackson.annotation.JsonIgnore private final java.util.Set<String> supplied = new java.util.HashSet<>();
    public boolean hasField(String field) { return supplied.contains(field); }
    @com.fasterxml.jackson.annotation.JsonSetter("age") public void setAge(Integer value) { this.age=value; supplied.add("age"); }
    @com.fasterxml.jackson.annotation.JsonSetter("gender") public void setGender(String value) { this.gender=value; supplied.add("gender"); }
    @com.fasterxml.jackson.annotation.JsonSetter("phone") public void setPhone(String value) { this.phone=value; supplied.add("phone"); }
    @com.fasterxml.jackson.annotation.JsonSetter("address") public void setAddress(String value) { this.address=value; supplied.add("address"); }
    @com.fasterxml.jackson.annotation.JsonSetter("allergies") public void setAllergies(String value) { this.allergies=value; supplied.add("allergies"); }
    @com.fasterxml.jackson.annotation.JsonSetter("bloodGroup") public void setBloodGroup(String value) { this.bloodGroup=value; supplied.add("bloodGroup"); }
}

