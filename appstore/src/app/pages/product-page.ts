import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { injectPageState } from "./page-state";

@Component({
  selector: "app-product-page",
  imports: [CommonModule, FormsModule],
  templateUrl: "./product-page.html",
})
export class ProductPage {
  readonly state = injectPageState();
}
