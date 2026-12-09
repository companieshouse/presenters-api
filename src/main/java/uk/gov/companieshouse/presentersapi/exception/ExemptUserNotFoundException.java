package uk.gov.companieshouse.presentersapi.exception;

public class ExemptUserNotFoundException extends RuntimeException {
	public ExemptUserNotFoundException(String message) {
		super(message);
	}
}
