package com.example.werewolf.controller;

public class HandCardView { // 手札のカード1枚分の画面に表示する項目

	private String name; // カード名
	private Integer cost; // カードの使用にかかるコスト
	private String timing; // カードを使うタイミング（昼/夜）
	private String effectType; // カードの効果の種類（被疑心操作・情報取得など）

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
