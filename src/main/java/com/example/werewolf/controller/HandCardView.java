package com.example.werewolf.controller;

public class HandCardView {

	private String name;
	private Integer cost;
	private String timing;
	private String effectType;

	public HandCardView() {
	}

	public HandCardView(String name, Integer cost, String timing, String effectType) {
		this.name = name;
		this.cost = cost;
		this.timing = timing;
		this.effectType = effectType;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public Integer getCost() {
		return cost;
	}

	public void setCost(Integer cost) {
		this.cost = cost;
	}

	public String getTiming() {
		return timing;
	}

	public void setTiming(String timing) {
		this.timing = timing;
	}

	public String getEffectType() {
		return effectType;
	}

	public void setEffectType(String effectType) {
		this.effectType = effectType;
	}
}
