package uk.gov.companieshouse.presentersapi.model.dao;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import java.time.LocalDateTime;

/**
 * A person who is exempt from identity verification stored in the {@code exempt_users} MongoDB collection.
 */
@Document(collection = "exempt_users")
public class ExemptUserDao {

    private static final String EMAIL_FIELD_NAME = "email";
    private static final String ORGANISATION_FIELD_NAME = "organisation";
    private static final String CREATED_AT_FIELD_NAME = "created_at";
    private static final String UPDATED_AT_FIELD_NAME = "updated_at";
    private static final String FORENAME_FIELD_NAME = "forename";
    private static final String SURNAME_FIELD_NAME = "surname";
    private static final String EXEMPT_PRESENTER_STATEMENT_FIELD_NAME = "exempt_presenter_statement";

    @Id
    private String id;

    @Field(EMAIL_FIELD_NAME)
    private String email;

    @Field(ORGANISATION_FIELD_NAME)
    private String organisation;

    @Field(CREATED_AT_FIELD_NAME)
    private LocalDateTime createdAt;

    @Field(UPDATED_AT_FIELD_NAME)
    private LocalDateTime updatedAt;

    @Field(FORENAME_FIELD_NAME)
    private String forename;

    @Field(SURNAME_FIELD_NAME)
    private String surname;

    @Field(EXEMPT_PRESENTER_STATEMENT_FIELD_NAME)
    private String exemptPresenterStatement;

    public String getForename(){
        return forename;
    }

    public String getSurname(){
        return surname;
    }

    /**
     * Returns the forename and surname separated by a space.
     */
    public String getFullName(){
        return forename+" "+surname;
    }

    /**
     * Returns the exempt user's email address.
     */
    public String getEmail() {
        return email;
    }

    /**
     * Returns the record ID.
     */
    public String getId(){
        return id;
    }

    /**
     * Returns the statement the exempt user makes when presenting.
     */
    public String getExemptPresenterStatement() {
        return exemptPresenterStatement;
    }

    /**
     * Returns the name of the organisation the exempt user represents.
     */
    public String getOrganisation() {
        return organisation;
    }

    /**
     * Returns when the record was created.
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Returns when the record was last updated.
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Sets the exempt user's email address.
     */
    public void setEmail(String email){
        this.email = email;
    }

    /**
     * Sets the record ID.
     */
    public void setId(String id){
        this.id = id;
    }
}
