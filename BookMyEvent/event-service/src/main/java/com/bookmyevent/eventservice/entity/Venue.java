package com.bookmyevent.eventservice.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// @Embeddable = value object: no id, no own table. Its fields become columns of the owning entity.
@Embeddable
public class Venue {

	@Column(name = "venue_name")
	private String name;

	@Column(name = "city", nullable = false)
	private String city;

	@Column(name = "address")
	private String address;

	public Venue() {
	}

	public Venue(String name, String city, String address) {
		this.name = name;
		this.city = city;
		this.address = address;
	}

	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getCity() { return city; }
	public void setCity(String city) { this.city = city; }
	public String getAddress() { return address; }
	public void setAddress(String address) { this.address = address; }
}
